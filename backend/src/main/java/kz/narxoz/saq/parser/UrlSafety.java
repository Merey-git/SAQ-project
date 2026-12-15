package kz.narxoz.saq.parser;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;

/**
 * Защита от SSRF: сервис скачивает страницы по ссылкам пользователей, поэтому
 * запрещены не-HTTP схемы и адреса внутренней сети (localhost, 10.x, 192.168.x и т. п.).
 */
public final class UrlSafety {
    private static final Set<String> MARKETPLACES = Set.of("krisha.kz", "www.krisha.kz", "m.krisha.kz",
            "kolesa.kz", "www.kolesa.kz", "m.kolesa.kz", "olx.kz", "www.olx.kz", "m.olx.kz");

    private UrlSafety() {
    }

    public static URI requirePublicHttpUrl(String raw) {
        return requirePublicHttpUrl(raw, false);
    }

    static URI requirePublicHttpUrl(String raw, boolean marketplacesOnly) {
        URI uri;
        try {
            uri = URI.create(raw.trim());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new UnsafeUrlException("Некорректная ссылка");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new UnsafeUrlException("Поддерживаются только ссылки http и https");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new UnsafeUrlException("В ссылке нет адреса сайта");
        }
        if (marketplacesOnly && (!scheme.equals("https") || uri.getRawUserInfo() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)
                || !MARKETPLACES.contains(uri.getHost().toLowerCase(Locale.ROOT)))) {
            throw new UnsafeUrlException("Демоверсия принимает только HTTPS-ссылки Krisha.kz, Kolesa.kz и OLX.kz");
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                if (address.isLoopbackAddress() || address.isAnyLocalAddress() || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress() || address.isMulticastAddress()) {
                    throw new UnsafeUrlException("Ссылки на внутренние адреса запрещены");
                }
            }
        } catch (UnknownHostException e) {
            throw new UnsafeUrlException("Сайт не найден: " + uri.getHost());
        }
        return uri;
    }

    public static class UnsafeUrlException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public UnsafeUrlException(String message) {
            super(message);
        }
    }
}
