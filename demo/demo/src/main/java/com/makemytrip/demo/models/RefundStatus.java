package com.makemytrip.demo.models;

// NONE: nothing to pay back. PENDING: not sent yet. PROCESSED: sent to the bank. COMPLETED: the wait is over.
public enum RefundStatus {
    NONE, PENDING, PROCESSED, COMPLETED
}
