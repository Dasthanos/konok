package konok.kg.konok.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import konok.kg.konok.exception.AiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.RestClient;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Тесты с пометкой @EnabledIfEnvironmentVariable ходят в настоящий Gemini.
 * Они запускаются, только если задана переменная окружения AI_API_KEY, иначе пропускаются.
 */
class GeminiClientTest {

    private static final String MODEL = Objects.requireNonNullElse(System.getenv("AI_MODEL"), "gemini-3.5-flash-lite");

    private static final String SCHEMA = """
            {
              "type": "object",
              "properties": {
                "days":   {"type": ["integer", "null"]},
                "budget": {"type": ["integer", "null"]},
                "region": {"type": ["string", "null"],
                           "enum": ["CHUY", "ISSYK_KUL", "NARYN", "TALAS", "JALAL_ABAD", "OSH", "BATKEN", null]}
              },
              "required": ["days", "budget", "region"]
            }
            """;

    private static GeminiClient client(String apiKey) {
        return new GeminiClient(RestClient.builder(), new ObjectMapper(), apiKey, MODEL);
    }

    @Test
    void withoutKeyThrowsAiException() {
        GeminiClient noKey = client("");

        assertThat(noKey.isEnabled()).isFalse();
        assertThatThrownBy(() -> noKey.generateJson("x", "y", SCHEMA))
                .isInstanceOf(AiException.class)
                .hasMessageContaining("AI_API_KEY");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "AI_API_KEY", matches = ".+")
    void realRequestReturnsJsonBySchema() {
        JsonNode json = client(System.getenv("AI_API_KEY")).generateJson(
                "Разбери запрос туриста о поездке по Кыргызстану. Бюджет в долларах США. Если чего-то нет в тексте, ставь null.",
                "5 дней, лошади, юрты, $600, Нарын",
                SCHEMA);

        assertThat(json.path("days").asInt()).isEqualTo(5);
        assertThat(json.path("budget").asInt()).isEqualTo(600);
        assertThat(json.path("region").asText()).isEqualTo("NARYN");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "AI_API_KEY", matches = ".+")
    void wrongKeyThrowsAiException() {
        assertThatThrownBy(() -> client("wrong-key").generateJson("x", "y", SCHEMA))
                .isInstanceOf(AiException.class)
                .hasMessageContaining("HTTP 400");
    }
}
