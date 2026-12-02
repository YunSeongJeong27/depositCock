/** 확인 댓글 화면의 긴 문장. 규칙은 common.ts 맨 위 */
export const replyText = {
  help: '주문이 생기거나 바뀌면 입금콕이 구매자별 확인 댓글을 만들어 둡니다. 확인하고 [보내기]를 눌러야 밴드에 달립니다. 밴드는 특정 댓글에 답글을 달 수 없어서 글 아래 새 댓글로 달립니다.',
  sendingHelp: (seconds: number) => `밴드 규칙 때문에 ${seconds}초 간격으로 하나씩 보냅니다.`,
  empty: '보낼 확인 댓글이 없습니다.',
  confirmSendAll: (count: number) => `확인 댓글 ${count}개를 밴드에 보낼까요?`,
  confirmSkipAll: (count: number) => `보내기 전 확인 댓글 ${count}개를 모두 건너뛸까요?`,
  confirmRemove: '이 확인 댓글을 밴드에서 지울까요?',
  notFoundYet: '밴드에서 아직 찾지 못했습니다. 다음 가져오기 뒤에 지울 수 있습니다.',
  doneHelp: '보낸 것과 건너뛴 것입니다 (최근 300개).',
}
