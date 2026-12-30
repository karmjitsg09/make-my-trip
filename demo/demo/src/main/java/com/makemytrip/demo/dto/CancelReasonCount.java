package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.CancelReason;

public record CancelReasonCount(CancelReason reason, long count) {
}
