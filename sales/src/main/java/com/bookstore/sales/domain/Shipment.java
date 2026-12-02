package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.validation.Guard;

import java.util.regex.Pattern;

/**
 * The courier that carries an order's parcel and the number the customer follows it with (ORD-12).
 *
 * @param carrier        the courier's name, for example {@code "Yurtiçi Kargo"}; trimmed
 * @param trackingNumber the courier's tracking number: letters, digits and hyphens; trimmed
 */
public record Shipment(String carrier, String trackingNumber) {

    /** The longest courier name. */
    public static final int CARRIER_MAX_LENGTH = 60;

    /** The longest tracking number. */
    public static final int TRACKING_NUMBER_MAX_LENGTH = 40;

    private static final Pattern TRACKING_NUMBER = Pattern.compile("[A-Za-z0-9-]+");

    /** Trims both values and checks them. */
    public Shipment {
        carrier = Guard.requireText(carrier, "carrier", CARRIER_MAX_LENGTH);
        trackingNumber = Guard.requireMatches(
                Guard.requireText(trackingNumber, "trackingNumber", TRACKING_NUMBER_MAX_LENGTH),
                TRACKING_NUMBER, "trackingNumber", "must contain only letters, digits and hyphens");
    }
}
