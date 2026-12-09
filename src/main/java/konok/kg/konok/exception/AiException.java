package konok.kg.konok.exception;

import org.springframework.http.HttpStatus;

/**
 * AI не ответил или ответил мусором: нет ключа, лимит (429), таймаут, невалидный JSON.
 * Сервисы ловят именно её и включают запасной режим без AI.
 * Если не поймать, клиент получит 503 {"error": "..."}.
 */
public class AiException extends ApiException {

    public AiException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    public AiException(String message, Throwable cause) {
        this(message);
        initCause(cause);
    }
}
