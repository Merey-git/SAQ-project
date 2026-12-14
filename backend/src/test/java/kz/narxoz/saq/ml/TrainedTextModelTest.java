package kz.narxoz.saq.ml;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrainedTextModelTest {
    private final TrainedTextModel model = new TrainedTextModel(new ObjectMapper());

    TrainedTextModelTest() throws Exception { }

    @Test
    void javaInferenceMatchesIndependentPythonReferences() {
        try (var input = getClass().getResourceAsStream("/ml/python-reference.json")) {
            var references = new ObjectMapper().readTree(input);
            for (var reference : references) {
                var prediction = model.predict(reference.get("text").asText());
                if (reference.get("score").isNull()) assertNull(prediction.score());
                else assertEquals(reference.get("score").asDouble(), prediction.score(), 1e-8);
            }
        } catch (Exception e) { throw new AssertionError(e); }
    }

    @Test
    void unknownOrEmptyTextAbstainsInsteadOfClaimingSafety() {
        assertNull(model.predict("").score());
        assertNull(model.predict("xyzzy qwerty foobar").score());
        assertEquals("INSUFFICIENT_DATA", model.predict("Телефон").status());
    }
}
