package com.billing.util;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Deterministic shop-logo generation shared by the SVG endpoint and the
 * on-screen preview (the Angular side must mirror {@link #colorFor(String)}).
 *
 * <p>Only alphanumeric text is accepted so the generated SVG cannot be used for
 * markup injection.</p>
 */
public final class ShopLogoUtil {

    private static final Pattern SAFE_TEXT = Pattern.compile("^[A-Za-z0-9]{1,10}$");
    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private ShopLogoUtil() {
    }

    public static boolean isSafeText(String text) {
        return text != null && SAFE_TEXT.matcher(text.trim()).matches();
    }

    public static boolean isHexColor(String color) {
        return color != null && HEX_COLOR.matcher(color.trim()).matches();
    }

    public static String normalize(String text) {
        return text == null ? null : text.trim().toUpperCase(Locale.ROOT);
    }

    /** Integer hash -> hue (0-359), saturation 62%, lightness 38% -> #rrggbb. */
    public static String colorFor(String text) {
        String normalized = normalize(text);
        if (normalized == null) {
            normalized = "";
        }
        int hash = 0;
        for (int i = 0; i < normalized.length(); i++) {
            hash = hash * 31 + normalized.charAt(i);
        }
        long unsignedHash = Integer.toUnsignedLong(hash);
        int hue = (int) (unsignedHash % 360L);
        return hslToHex(hue, 62, 38);
    }

    public static String svg(String text) {
        return svg(text, null);
    }

    /**
     * Same SVG as {@link #svg(String)} but honours an explicit stored colour.
     * Falls back to the deterministic colour when {@code color} is absent or
     * not a valid hex value.
     */
    public static String svg(String text, String color) {
        String label = normalize(text);
        if (!isSafeText(label)) {
            throw new IllegalArgumentException("Shop logo text must be 1-10 letters or numbers");
        }
        String fill = isHexColor(color) ? color.trim().toLowerCase(Locale.ROOT) : colorFor(label);
        int fontSize = label.length() <= 3 ? 40 : label.length() == 4 ? 32 : 26;
        // Explicit width/height make the SVG's intrinsic size deterministic for
        // html2canvas (which reads img.naturalWidth/naturalHeight and ignores
        // CSS object-fit). viewBox keeps the content scalable.
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\" viewBox=\"0 0 100 100\" role=\"img\" aria-label=\""
                + label + "\">"
                + "<circle cx=\"50\" cy=\"50\" r=\"48\" fill=\"" + fill + "\"/>"
                + "<text x=\"50\" y=\"50\" dy=\"0.35em\" text-anchor=\"middle\" fill=\"#ffffff\""
                + " font-family=\"Inter, Arial, sans-serif\" font-size=\"" + fontSize + "\""
                + " font-weight=\"700\" letter-spacing=\"0.5\">" + label + "</text>"
                + "</svg>";
    }

    private static String hslToHex(int hue, int saturation, int lightness) {
        double s = saturation / 100.0;
        double l = lightness / 100.0;
        double c = (1 - Math.abs(2 * l - 1)) * s;
        double x = c * (1 - Math.abs(((hue / 60.0) % 2) - 1));
        double m = l - c / 2;

        double r = 0;
        double g = 0;
        double b = 0;
        if (hue < 60) {
            r = c;
            g = x;
        } else if (hue < 120) {
            r = x;
            g = c;
        } else if (hue < 180) {
            g = c;
            b = x;
        } else if (hue < 240) {
            g = x;
            b = c;
        } else if (hue < 300) {
            r = x;
            b = c;
        } else {
            r = c;
            b = x;
        }

        return String.format(Locale.ROOT, "#%02x%02x%02x",
                Math.round((r + m) * 255),
                Math.round((g + m) * 255),
                Math.round((b + m) * 255));
    }
}
