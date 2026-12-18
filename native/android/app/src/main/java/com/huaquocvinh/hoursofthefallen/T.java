package com.huaquocvinh.hoursofthefallen;

/** The app's own words, in Vietnamese and English, like tr() in the web game. Vietnamese comes first. */
final class T {
    static String lang = "vi";

    static String tr(String vi, String en) { return "en".equals(lang) ? en : vi; }

    private T() { }
}
