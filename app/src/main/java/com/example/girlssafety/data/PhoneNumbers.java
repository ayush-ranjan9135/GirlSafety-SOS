package com.example.girlssafety.data;

/** Phone number checks for trusted contacts. Pure Java so it can be unit tested. */
public final class PhoneNumbers {
    private PhoneNumbers() {
    }

    /** Keeps digits and a leading plus sign; drops spaces, dashes and brackets. */
    public static String normalize(String raw) {
        if (raw == null) return "";
        StringBuilder out = new StringBuilder();
        for (char c : raw.trim().toCharArray()) {
            int digit = Character.digit(c, 10);
            if (digit >= 0) {
                out.append((char) ('0' + digit));
            } else if (c == '+' && out.length() == 0) {
                out.append('+');
            }
        }
        return out.toString();
    }

    /** True for a personal number. Short codes such as 112 cannot receive an alert text. */
    public static boolean isValid(String raw) {
        if (raw == null || !raw.trim().matches("[+\\d\\s()./-]+")) return false;
        int digits = normalize(raw).replace("+", "").length();
        return digits >= 7 && digits <= 15;
    }

    /** Treats +91 98765 43210, 09876543210 and 9876543210 as the same person. */
    public static boolean same(String a, String b) {
        String x = normalize(a).replace("+", "");
        String y = normalize(b).replace("+", "");
        if (x.length() >= 10 && y.length() >= 10) {
            return x.substring(x.length() - 10).equals(y.substring(y.length() - 10));
        }
        return x.equals(y);
    }
}
