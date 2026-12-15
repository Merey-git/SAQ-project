package kz.narxoz.saq.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import kz.narxoz.saq.ml.ListingAgent;
import kz.narxoz.saq.ml.TrainedTextModel;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class MessageCheckController {
    private final ListingAgent agent;
    private final TrainedTextModel model;

    public MessageCheckController(ListingAgent agent, TrainedTextModel model) {
        this.agent = agent;
        this.model = model;
    }

    @PostMapping("/messages/check")
    public ListingAgent.Assessment check(@Valid @RequestBody MessageRequest request) {
        return agent.analyzeMessage(request.text());
    }

    @GetMapping("/messages/model")
    public TrainedTextModel.ModelInfo info() { return model.info(); }

    public record MessageRequest(
            @NotBlank(message = "Вставьте текст сообщения")
            @Size(max = 5000, message = "Не больше 5000 символов") String text) { }
}
