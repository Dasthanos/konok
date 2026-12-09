package konok.kg.konok.exception;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import konok.kg.konok.dto.ErrorDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Ловит все ошибки из контроллеров и отдаёт их в одном формате: {"error": "..."}.
 * Фронтенду не нужно разбирать разные виды ошибок: всегда есть поле error.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Наши собственные ошибки из сервисов (404, 403, 409...). */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorDto> handleApi(ApiException ex) {
        return error(ex.getStatus(), ex.getMessage());
    }

    /** Не прошла проверка @Valid: берём текст первой ошибки. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorDto> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .orElse("Некорректные данные");
        return error(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Тело запроса не JSON или поле не того типа.
     * Если Jackson знает, какое поле не подошло, называем его: «Неверное значение поля region. Допустимо: ...».
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorDto> handleBadJson(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof MismatchedInputException mie && !mie.getPath().isEmpty()) {
            StringBuilder field = new StringBuilder();
            for (JsonMappingException.Reference ref : mie.getPath()) {
                if (ref.getFieldName() != null) {
                    field.append(field.isEmpty() ? "" : ".").append(ref.getFieldName());
                } else {
                    field.append('[').append(ref.getIndex()).append(']');
                }
            }
            Class<?> type = mie.getTargetType();
            String hint = "";
            if (type != null && type.isEnum()) {
                hint = ". Допустимо: " + Arrays.stream(type.getEnumConstants()).map(String::valueOf).collect(Collectors.joining(", "));
            } else if (type == LocalDate.class) {
                hint = ". Формат даты: ГГГГ-ММ-ДД, например 2026-12-20";
            }
            return error(HttpStatus.BAD_REQUEST, "Неверное значение поля " + field + hint);
        }
        return error(HttpStatus.BAD_REQUEST, "Некорректный JSON в запросе");
    }

    /** Нет заголовка X-User-Id: пользователь не вошёл. */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorDto> handleMissingHeader(MissingRequestHeaderException ex) {
        if ("X-User-Id".equalsIgnoreCase(ex.getHeaderName())) {
            return error(HttpStatus.UNAUTHORIZED, "Нужно войти: нет заголовка X-User-Id");
        }
        return error(HttpStatus.BAD_REQUEST, "Нет заголовка " + ex.getHeaderName());
    }

    /** Например, /api/guides/abc вместо числа или неизвестный регион в ?region=. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorDto> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return error(HttpStatus.BAD_REQUEST, "Неверное значение параметра " + ex.getName());
    }

    /** Всё остальное. Стандартные ошибки Spring (404 пути, 405 метода) сохраняют свой код. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorDto> handleOther(Exception ex) {
        if (ex instanceof ErrorResponse springError) {
            HttpStatusCode status = springError.getStatusCode();
            return ResponseEntity.status(status).body(new ErrorDto("Ошибка запроса: " + status.value()));
        }
        log.error("Необработанная ошибка", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера");
    }

    private ResponseEntity<ErrorDto> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorDto(message));
    }
}
