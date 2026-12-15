package kz.narxoz.saq.parser;

import kz.narxoz.saq.config.FraudProperties;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import org.jsoup.Connection;
import org.jsoup.HttpStatusException;
import org.jsoup.Jsoup;
import org.jsoup.UnsupportedMimeTypeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.URI;

/**
 * Скачивает страницу объявления (только публичные http/https адреса) и разбирает её.
 * Редиректы обрабатываются вручную: каждый новый адрес снова проходит проверку UrlSafety,
 * чтобы редирект не увёл запрос во внутреннюю сеть (защита от SSRF).
 */
@Component
public class UrlListingFetcher {

    private static final Logger log = LoggerFactory.getLogger(UrlListingFetcher.class);
    private static final int MAX_REDIRECTS = 5;

    private final FraudProperties.UrlFetch settings;

    public UrlListingFetcher(FraudProperties properties) {
        this.settings = properties.urlFetch();
    }

    public ListingData fetch(String url, Category category, String segment, String city) {
        URI uri = UrlSafety.requirePublicHttpUrl(url, settings.marketplacesOnly());
        try {
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                Connection.Response response = Jsoup.connect(uri.toString())
                        .userAgent(settings.userAgent())
                        .header("Accept", "text/html,application/xhtml+xml")
                        .header("Accept-Language", "ru-RU,ru;q=0.9,kk;q=0.8,en;q=0.7")
                        .timeout(settings.timeoutMs())
                        .followRedirects(false)
                        .ignoreHttpErrors(true)
                        .maxBodySize(5 * 1024 * 1024)
                        .execute();
                int status = response.statusCode();
                if (status >= 300 && status < 400 && response.hasHeader("Location")) {
                    uri = UrlSafety.requirePublicHttpUrl(uri.resolve(response.header("Location")).toString(),
                            settings.marketplacesOnly());
                    continue;
                }
                if (status != 200) {
                    log.warn("Загрузка {} вернула HTTP {}", uri, status);
                    throw new ListingFetchException(reasonFor(status));
                }
                String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
                if ((host.equals("kolesa.kz") || host.endsWith(".kolesa.kz")
                        || host.equals("krisha.kz") || host.endsWith(".krisha.kz"))
                        && !uri.getPath().matches("/a/show/\\d+/?")) {
                    throw new ListingFetchException("Нужна страница конкретного объявления; сайт вернул каталог или главную страницу");
                }
                if ((host.equals("olx.kz") || host.endsWith(".olx.kz"))
                        && !uri.getPath().contains("/obyavlenie/")) {
                    throw new ListingFetchException("Нужна страница конкретного объявления OLX, а не каталог");
                }
                return ListingPageParser.parse(response.parse(), uri.toString(), category, segment, city);
            }
            throw new ListingFetchException("Слишком много перенаправлений");
        } catch (SocketTimeoutException e) {
            log.warn("Таймаут загрузки {}", uri);
            throw new ListingFetchException("Сайт не ответил за " + settings.timeoutMs() / 1000 + " с");
        } catch (UnsupportedMimeTypeException e) {
            throw new ListingFetchException("По ссылке не HTML-страница");
        } catch (HttpStatusException e) {
            throw new ListingFetchException(reasonFor(e.getStatusCode()));
        } catch (IOException e) {
            log.warn("Не удалось загрузить {}: {}", uri, e.toString());
            throw new ListingFetchException("Нет соединения с сайтом");
        }
    }

    private static String reasonFor(int status) {
        return switch (status) {
            case 401, 403, 429 -> "Площадка блокирует автоматическую загрузку (HTTP " + status + ")";
            case 404, 410 -> "Объявление не найдено или снято с публикации (HTTP " + status + ")";
            default -> "Сайт ответил ошибкой HTTP " + status;
        };
    }

    public static class ListingFetchException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public ListingFetchException(String message) {
            super(message);
        }
    }
}
