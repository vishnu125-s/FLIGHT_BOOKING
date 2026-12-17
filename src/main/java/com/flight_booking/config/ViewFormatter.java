package com.flight_booking.config;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

@Component("fmt")
public class ViewFormatter {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");
    private static final DateTimeFormatter DATE_ONLY = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME_ONLY = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    public String dt(Instant instant) {
        if (instant == null) {
            return "-";
        }
        return DISPLAY.format(instant.atZone(ZoneId.systemDefault()));
    }

    public String date(Instant instant) {
        if (instant == null) {
            return "-";
        }
        return DATE_ONLY.format(instant.atZone(ZoneId.systemDefault()));
    }

    public String time(Instant instant) {
        if (instant == null) {
            return "-";
        }
        return TIME_ONLY.format(instant.atZone(ZoneId.systemDefault()));
    }

    public String inputDt(Instant instant) {
        if (instant == null) {
            return "";
        }
        return INPUT.format(instant.atZone(ZoneId.systemDefault()));
    }
}
