package com.depositcock.reply;

import java.util.Map;

import com.depositcock.reply.ReplyDtos.EditRequest;
import com.depositcock.reply.ReplyDtos.IdsRequest;
import com.depositcock.reply.ReplyDtos.RepliesResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/group-buys/{groupBuyId}/replies")
@RequiredArgsConstructor
public class ReplyController {

    private final ReplyService service;

    @GetMapping
    public RepliesResponse list(@PathVariable Long groupBuyId) {
        return service.list(groupBuyId);
    }

    @PutMapping("/{replyId}")
    public void edit(@PathVariable Long groupBuyId, @PathVariable Long replyId, @Valid @RequestBody EditRequest request) {
        service.edit(groupBuyId, replyId, request.body());
    }

    @PostMapping("/send")
    public Map<String, Integer> send(@PathVariable Long groupBuyId, @Valid @RequestBody IdsRequest request) {
        return Map.of("queued", service.send(groupBuyId, request.ids()));
    }

    @PostMapping("/send-all")
    public Map<String, Integer> sendAll(@PathVariable Long groupBuyId) {
        return Map.of("queued", service.sendAll(groupBuyId));
    }

    @PostMapping("/{replyId}/skip")
    public void skip(@PathVariable Long groupBuyId, @PathVariable Long replyId) {
        service.skip(groupBuyId, replyId);
    }

    @PostMapping("/skip-all")
    public Map<String, Integer> skipAll(@PathVariable Long groupBuyId) {
        return Map.of("skipped", service.skipAll(groupBuyId));
    }

    @PostMapping("/cancel-queued")
    public Map<String, Integer> cancelQueued(@PathVariable Long groupBuyId) {
        return Map.of("cancelled", service.cancelQueued(groupBuyId));
    }

    @PostMapping("/{replyId}/remove-from-band")
    public void removeFromBand(@PathVariable Long groupBuyId, @PathVariable Long replyId) {
        service.removeFromBand(groupBuyId, replyId);
    }
}
