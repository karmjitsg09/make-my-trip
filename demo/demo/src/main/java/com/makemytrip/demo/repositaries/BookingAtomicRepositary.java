package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.dto.AdminBookingSearchRequest;
import com.makemytrip.demo.dto.CancelReasonCount;
import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.CancelReason;
import com.makemytrip.demo.models.PaymentMode;
import com.makemytrip.demo.models.PaymentStatus;
import com.makemytrip.demo.models.Refund;
import com.makemytrip.demo.models.RefundStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

// Atomic booking updates so expiry and payment can never both win.
@Repository
public class BookingAtomicRepositary {

    private final MongoTemplate mongoTemplate;

    public BookingAtomicRepositary(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public List<String> findExpiredPendingIds(Instant now, int limit) {
        Query query = new Query(Criteria.where("status").is(BookingStatus.PENDING)
                .and("holdExpiresAt").lte(now)
                .and("inventoryReleased").is(false))
                .with(Sort.by(Sort.Direction.ASC, "holdExpiresAt"))
                .limit(limit);
        query.fields().include("_id");
        return mongoTemplate.find(query, Booking.class).stream().map(Booking::getId).toList();
    }

    // Only one caller can change a booking from PENDING to EXPIRED with inventoryReleased=true.
    public Optional<Booking> claimExpiredBooking(String id, Instant now) {
        Query query = new Query(Criteria.where("_id").is(id)
                .and("status").is(BookingStatus.PENDING)
                .and("holdExpiresAt").lte(now)
                .and("inventoryReleased").is(false));
        Update update = new Update()
                .set("status", BookingStatus.EXPIRED)
                .set("paymentStatus", PaymentStatus.FAILED)
                .set("expiredAt", now)
                .set("inventoryReleased", true);
        Booking updated = mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), Booking.class);
        return Optional.ofNullable(updated);
    }

    // Only succeeds if the booking is still PENDING and the 10-minute hold has not ended.
    public Optional<Booking> confirmBookingAtomically(String id, String userId, Instant now, String paymentId) {
        Query query = new Query(Criteria.where("_id").is(id)
                .and("userId").is(userId)
                .and("status").is(BookingStatus.PENDING)
                .and("holdExpiresAt").gt(now));
        Update update = new Update()
                .set("status", BookingStatus.CONFIRMED)
                .set("paymentStatus", PaymentStatus.PAID)
                .set("paymentId", paymentId)
                .set("paidAt", now);
        Booking updated = mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), Booking.class);
        return Optional.ofNullable(updated);
    }

    // Only one request can move a booking out of the state the user saw, so it is cancelled and refunded once.
    public Optional<Booking> cancelAtomically(
            String id, String userId, BookingStatus expected, CancelReason reason, Refund refund, Instant now) {
        Query query = new Query(Criteria.where("_id").is(id)
                .and("userId").is(userId)
                .and("status").is(expected)
                .and("inventoryReleased").is(false));
        Update update = new Update()
                .set("status", BookingStatus.CANCELLED)
                .set("cancelReason", reason)
                .set("cancelledAt", now)
                .set("refund", refund)
                .set("inventoryReleased", true);
        if (expected == BookingStatus.PENDING) {
            update.set("paymentStatus", PaymentStatus.FAILED);
        }
        Booking updated = mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), Booking.class);
        return Optional.ofNullable(updated);
    }

    public List<Booking> findDueRefunds(Instant now, int limit) {
        Query query = new Query(Criteria.where("refund.status").in(RefundStatus.PENDING, RefundStatus.PROCESSED)
                .and("refund.nextStepAt").lte(now))
                .with(Sort.by(Sort.Direction.ASC, "refund.nextStepAt"))
                .limit(limit);
        return mongoTemplate.find(query, Booking.class);
    }

    // Moves the retry time forward. Returns false if another server already did.
    public boolean claimRefund(String id, Instant seenNextStep, Instant retryAt) {
        Query query = new Query(Criteria.where("_id").is(id)
                .and("refund.status").is(RefundStatus.PENDING)
                .and("refund.nextStepAt").is(seenNextStep));
        return mongoTemplate.updateFirst(query, new Update().set("refund.nextStepAt", retryAt), Booking.class)
                .getModifiedCount() == 1;
    }

    public void markRefundProcessed(String id, String refundId, Instant now, Instant expectedBy) {
        Query query = new Query(Criteria.where("_id").is(id).and("refund.status").is(RefundStatus.PENDING));
        Update update = new Update()
                .set("refund.status", RefundStatus.PROCESSED)
                .set("refund.refundId", refundId)
                .set("refund.processedAt", now)
                .set("refund.expectedBy", expectedBy)
                .set("refund.nextStepAt", expectedBy);
        mongoTemplate.updateFirst(query, update, Booking.class);
    }

    public void completeRefund(String id, Instant now) {
        Query query = new Query(Criteria.where("_id").is(id).and("refund.status").is(RefundStatus.PROCESSED));
        Update update = new Update()
                .set("refund.status", RefundStatus.COMPLETED)
                .set("refund.completedAt", now)
                .unset("refund.nextStepAt")
                .set("paymentStatus", PaymentStatus.REFUNDED);
        mongoTemplate.updateFirst(query, update, Booking.class);
    }

    public List<CancelReasonCount> countCancelReasons() {
        Aggregation steps = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("cancelReason").ne(null)),
                Aggregation.group("cancelReason").count().as("count"),
                Aggregation.project("count").and("_id").as("reason"),
                Aggregation.sort(Sort.by(Sort.Order.desc("count"), Sort.Order.asc("reason"))));
        return mongoTemplate.aggregate(steps, Booking.class, CancelReasonCount.class).getMappedResults();
    }

    // Keeps the first payment order. A second click on Pay cannot replace it.
    public Optional<Booking> savePaymentOrder(String id, String userId, PaymentMode mode, String orderId) {
        Query query = new Query(Criteria.where("_id").is(id)
                .and("userId").is(userId)
                .and("status").is(BookingStatus.PENDING)
                .orOperator(Criteria.where("paymentOrderId").is(null), Criteria.where("paymentMode").ne(mode)));
        Update update = new Update()
                .set("paymentMode", mode)
                .set("paymentOrderId", orderId);
        Booking updated = mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), Booking.class);
        return Optional.ofNullable(updated);
    }

    public List<Booking> findAdmin(AdminBookingSearchRequest request) {
        Query query = new Query(adminFilters(request))
                .with(PageRequest.of(request.page(), request.size(),
                        Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
        return mongoTemplate.find(query, Booking.class);
    }

    public long countAdmin(AdminBookingSearchRequest request) {
        return mongoTemplate.count(new Query(adminFilters(request)), Booking.class);
    }

    private Criteria adminFilters(AdminBookingSearchRequest request) {
        Criteria criteria = new Criteria();
        if (request.status() != null) {
            criteria = criteria.and("status").is(request.status());
        }
        if (request.type() != null) {
            criteria = criteria.and("type").is(request.type());
        }
        return criteria;
    }
}
