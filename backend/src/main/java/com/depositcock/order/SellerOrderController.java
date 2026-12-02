package com.depositcock.order;

import com.depositcock.order.OrderDtos.EditRequest;
import com.depositcock.order.OrderDtos.PickedUpRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 주문 관리. 바꾼 뒤 화면은 공구 상세(/api/group-buys/{id}/detail)를 다시 읽는다 */
@RestController
@RequestMapping("/api/group-buys/{groupBuyId}/orders/{orderId}")
@RequiredArgsConstructor
public class SellerOrderController {

    private final SellerOrderService service;

    @PostMapping("/picked-up")
    public void pickedUp(@PathVariable Long groupBuyId, @PathVariable Long orderId, @RequestBody PickedUpRequest request) {
        service.setPickedUp(groupBuyId, orderId, request.pickedUp());
    }

    @PutMapping
    public void edit(@PathVariable Long groupBuyId, @PathVariable Long orderId, @Valid @RequestBody EditRequest request) {
        service.edit(groupBuyId, orderId, request);
    }

    @PostMapping("/follow-comments")
    public void followComments(@PathVariable Long groupBuyId, @PathVariable Long orderId) {
        service.followComments(groupBuyId, orderId);
    }

    @PostMapping("/cancel")
    public void cancel(@PathVariable Long groupBuyId, @PathVariable Long orderId) {
        service.cancel(groupBuyId, orderId);
    }

    @PostMapping("/refunded")
    public void refunded(@PathVariable Long groupBuyId, @PathVariable Long orderId) {
        service.markRefunded(groupBuyId, orderId);
    }
}
