package hk.pawfect.booking;

/** What a person can do to a booking. Declaration order is the order actions are listed in the API. */
public enum BookingAction {
    ACCEPT,
    DECLINE,
    PAY,
    CHECK_IN,
    CHECK_OUT,
    CANCEL,
    SEND_MESSAGE,
    SEND_PHOTO_UPDATE,
    LEAVE_REVIEW
}
