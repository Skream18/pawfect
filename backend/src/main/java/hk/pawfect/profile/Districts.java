package hk.pawfect.profile;

import java.util.Set;

/** The districts the sitter profile form offers. Same ids as the frontend list. */
public final class Districts {

    public static final Set<String> IDS = Set.of(
            "tai-hang",
            "causeway-bay",
            "wan-chai",
            "north-point",
            "sai-ying-pun",
            "kennedy-town",
            "tsim-sha-tsui",
            "mong-kok",
            "kowloon-city",
            "sha-tin",
            "tseung-kwan-o",
            "sai-kung");

    private Districts() {
    }

    public static boolean contains(String id) {
        return id != null && IDS.contains(id);
    }
}
