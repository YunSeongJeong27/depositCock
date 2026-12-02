package com.depositcock.export;

import java.util.List;

import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.GroupBuyService;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 주문 정리표 엑셀 (v1 그대로 쓰는 기능, 2026-11-30 사용자 결정) */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ExportService {

    private final GroupBuyService groupBuyService;
    private final CustomerOrderRepository orderRepository;
    private final OrderSheetExcelWriter excelWriter;

    public record ExcelFile(String fileName, byte[] content) {
    }

    public ExcelFile orderSheet(Long groupBuyId) {
        GroupBuy groupBuy = groupBuyService.get(groupBuyId);
        List<CustomerOrder> orders = orderRepository.findByGroupBuyIdOrderByOrderNoAsc(groupBuy.getId());
        byte[] content = excelWriter.write(groupBuy, orders);
        return new ExcelFile("주문정리표_" + groupBuy.getTitle().replaceAll("[\\\\/:*?\"<>|]", "_") + ".xlsx", content);
    }
}
