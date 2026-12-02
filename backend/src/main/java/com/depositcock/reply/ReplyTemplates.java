package com.depositcock.reply;

import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.OrderItems;
import com.depositcock.settings.SettingKey;
import com.depositcock.settings.Settings;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 확인 댓글 문구 만들기 (13-5-4). 판매자가 설정에서 문구를 바꾼다.
 * 넣을 수 있는 값: {닉네임} {주문내용} {금액} {계좌} {공구}
 */
@Component
@RequiredArgsConstructor
public class ReplyTemplates {

    private final Settings settings;

    public boolean enabled(ReplyKind kind) {
        return settings.bool(switch (kind) {
            case ORDER -> SettingKey.REPLY_ORDER_ENABLED;
            case CANCEL -> SettingKey.REPLY_CANCEL_ENABLED;
            case PAID -> SettingKey.REPLY_PAID_ENABLED;
        });
    }

    public String render(ReplyKind kind, GroupBuy groupBuy, CustomerOrder order) {
        String template = settings.get(switch (kind) {
            case ORDER -> SettingKey.REPLY_ORDER_TEMPLATE;
            case CANCEL -> SettingKey.REPLY_CANCEL_TEMPLATE;
            case PAID -> SettingKey.REPLY_PAID_TEMPLATE;
        });
        int amount = kind == ReplyKind.PAID && order.getPaidAmount() != null ? order.getPaidAmount() : order.getExpectedAmount();
        return fill(template, order.getCustomer().getNickname(), order.itemsText(), OrderItems.won(amount),
                groupBuy.accountText(), groupBuy.getTitle());
    }

    /** 미리보기에도 쓴다 (설정 화면) */
    public static String fill(String template, String nickname, String items, String amount, String account, String title) {
        return template.replace("{닉네임}", nullToEmpty(nickname))
                .replace("{주문내용}", nullToEmpty(items))
                .replace("{금액}", nullToEmpty(amount))
                .replace("{계좌}", nullToEmpty(account))
                .replace("{공구}", nullToEmpty(title))
                .replaceAll("[ \\t]+", " ")
                .trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
