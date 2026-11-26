package laundry.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class DateTimeUtil {

    public static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // LocalDateTime -> text stored in the database (null stays null)
    public static String toText(LocalDateTime time) {
        return time == null ? null : time.format(FORMAT);
    }

    // Text from the database -> LocalDateTime (null or empty stays null)
    public static LocalDateTime fromText(String text) {
        return (text == null || text.isBlank()) ? null : LocalDateTime.parse(text, FORMAT);
    }
}