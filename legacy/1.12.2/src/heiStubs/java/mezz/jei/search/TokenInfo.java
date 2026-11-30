package mezz.jei.search;

public class TokenInfo {
    public final String token;
    public final PrefixInfo prefixInfo;

    public TokenInfo(String token, PrefixInfo prefixInfo) {
        this.token = token;
        this.prefixInfo = prefixInfo;
    }
}
