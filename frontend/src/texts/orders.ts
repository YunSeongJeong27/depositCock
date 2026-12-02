/** 주문·수령 체크 화면의 긴 문장. 규칙은 common.ts 맨 위 */
export const orderText = {
  confirmCancel: (orderNo: number, paid: boolean) =>
    `${orderNo}번 주문을 취소할까요?${paid ? ' 입금 확정된 주문이라 환불 필요로 표시됩니다.' : ''}\n\n판매자가 취소한 주문은 구매자가 다시 댓글을 달아도 자동으로 살아나지 않습니다. [댓글대로 맞추기]로 다시 살릴 수 있습니다.`,
  confirmUnconfirmPaid: '입금 확정을 취소할까요?',
  manualAmountInvalid: '입금액은 숫자로 입력해 주세요. 예: 35000',
  manualPaidHelp: '거래내역 없이 은행 앱으로 확인했거나 현장에서 받았으면 여기서 확정하세요. 현장에서 받았으면 입금자명에 "현장 결제"라고 적으세요.',
  confirmPickupUnpaid: (name: string) => `${name}님은 아직 입금 확인이 안 됐습니다. 그래도 수령 처리할까요?`,
  editHelp: '직접 고친 주문은 구매자가 댓글을 바꿔도 자동으로 바뀌지 않습니다. 다시 댓글을 따라가게 하려면 [댓글대로 맞추기]를 누르세요.',
  differs: '댓글 합계와 주문이 다릅니다.',
  differsWhy: (paid: boolean, pickedUp: boolean, manual: boolean, sellerCancelled: boolean) =>
    paid ? '입금 확정된 주문이라 자동으로 바꾸지 않았습니다. 바꾸려면 입금 확정을 취소한 뒤 [댓글대로 맞추기]를 누르세요.'
      : pickedUp ? '수령 완료된 주문이라 자동으로 바꾸지 않았습니다.'
        : manual ? '직접 고친 주문이라 자동으로 바꾸지 않았습니다.'
          : sellerCancelled ? '판매자가 취소한 주문이라 자동으로 살리지 않았습니다.'
            : '',
  reviewOnOrder: (count: number) => `이 구매자의 댓글 중 확인이 필요한 것이 ${count}개 있습니다. [댓글] 탭에서 정해 주세요.`,
}
