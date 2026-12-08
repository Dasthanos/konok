package konok.kg.konok.dto;

/**
 * Тело любой ошибки API: {"error": "Понятный текст"}.
 */
public record ErrorDto(String error) {
}
