package pedro.cost.control.utils;

import java.text.Normalizer;
import java.util.Locale;

public class TextNormalizer {
    private TextNormalizer() {}

    public static String key(String value) {
        return Normalizer.normalize(value.trim().replaceAll("\\s+", " "), Normalizer.Form.NFD)
                .replaceAll("\\p{Mn}+", "")
                .toLowerCase(Locale.ROOT);
    }
}
