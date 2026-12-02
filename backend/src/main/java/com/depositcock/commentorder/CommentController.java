package com.depositcock.commentorder;

import com.depositcock.commentorder.CommentDtos.CommentsResponse;
import com.depositcock.commentorder.CommentDtos.ResolveRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/group-buys/{groupBuyId}/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService service;

    @GetMapping
    public CommentsResponse list(@PathVariable Long groupBuyId) {
        return service.list(groupBuyId);
    }

    @PutMapping("/{commentId}/resolution")
    public void resolve(@PathVariable Long groupBuyId, @PathVariable Long commentId,
                        @Valid @RequestBody ResolveRequest request) {
        service.resolve(groupBuyId, commentId, request);
    }

    @DeleteMapping("/{commentId}/resolution")
    public void clearResolution(@PathVariable Long groupBuyId, @PathVariable Long commentId) {
        service.clearResolution(groupBuyId, commentId);
    }
}
