package com.depositcock.groupbuy;

import java.util.List;

import com.depositcock.commentorder.CommentSync;
import com.depositcock.commentorder.CommentSync.SyncResult;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuyDetail;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuyRequest;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuyResponse;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuySummary;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/group-buys")
@RequiredArgsConstructor
public class GroupBuyController {

    private final GroupBuyService service;
    private final GroupBuyViews views;
    private final CommentSync commentSync;

    @GetMapping
    public List<GroupBuySummary> list() {
        return views.list();
    }

    @PostMapping
    public GroupBuyResponse create(@Valid @RequestBody GroupBuyRequest request) {
        return views.response(service.create(request).getId());
    }

    @GetMapping("/{id}")
    public GroupBuyResponse get(@PathVariable Long id) {
        return views.response(id);
    }

    /** 공구 상세 화면 한 번에 (공구 + 요약 + 주문 목록) */
    @GetMapping("/{id}/detail")
    public GroupBuyDetail detail(@PathVariable Long id) {
        return views.detail(id);
    }

    @PutMapping("/{id}")
    public GroupBuyResponse update(@PathVariable Long id, @Valid @RequestBody GroupBuyRequest request) {
        service.update(id, request);
        return views.response(id);
    }

    @PostMapping("/{id}/close")
    public GroupBuyResponse close(@PathVariable Long id) {
        service.close(id);
        return views.response(id);
    }

    @PostMapping("/{id}/open")
    public GroupBuyResponse open(@PathVariable Long id) {
        service.open(id);
        return views.response(id);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    /** [지금 가져오기] */
    @PostMapping("/{id}/sync")
    public SyncResult sync(@PathVariable Long id) {
        return commentSync.sync(id);
    }

    /** [댓글 원문 지우기] (2026-12-02 Q4, 마감한 공구만) */
    @DeleteMapping("/{id}/comments")
    public void purgeComments(@PathVariable Long id) {
        service.purgeComments(id);
    }
}
