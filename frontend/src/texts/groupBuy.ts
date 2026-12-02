/** 공구 목록·등록·상세 화면의 긴 문장. 규칙은 common.ts 맨 위 */
export const groupBuyText = {
  emptyList: '아직 등록한 공구가 없습니다. 밴드에 공구 글을 올린 뒤 [새 공구 등록]을 누르세요.',
  chooseBand: '공구 글을 올린 밴드를 고르세요. 밴드 개발자센터 [밴드 계정 연동]에서 권한을 준 밴드만 보입니다.',
  noBands: '고를 수 있는 밴드가 없습니다. 밴드 개발자센터 [밴드 계정 연동]에서 공구 밴드를 골랐는지 확인해 주세요.',
  choosePost: '이 프로그램에 등록할 공구 글을 고르세요. 최신 글부터 보입니다.',
  bandWait: '밴드 서버에서 불러오는 중입니다. 밴드 규칙 때문에 몇 초 걸릴 수 있습니다.',
  productsHelp: '밴드 글에 적은 순서대로 상품을 넣으세요. 번호는 위에서부터 1번, 2번… 으로 붙습니다.',
  sizeHelp: '용량 (선택): 1.5KG, 500g, 1L 처럼 적으면 "3kg"로 적은 댓글을 개수로 바꿉니다.',
  keywordsHelp: '자동 인식 문구: 댓글에 이 말이 있으면 이 상품으로 봅니다. 줄임말·자주 틀리는 글자도 넣어 두세요. 수량은 문구 바로 오른쪽에서 찾습니다.',
  keywordPlaceholder: '문구 입력 후 Enter',
  numberKeywords: '"1번 2개"처럼 상품 번호로도 인식',
  adminNamesHelp: '부운영자처럼 주문이 아닌 댓글을 다는 사람의 밴드 이름을 쉼표로 구분해 적으세요. 판매자 본인 댓글은 자동으로 뺍니다.',
  accountHelp: '확인 댓글 {계좌} 자리에 들어가고, 입금 대조 때 거래내역서 계좌와 비교합니다.',
  guideTitle: '밴드 공구 글에 붙일 주문 방법 안내',
  guideHelp: '복사해서 밴드 공구 글 맨 아래에 붙여 주세요. 구매자가 이 모양으로 댓글을 달면 바로 집계됩니다.',
  sharedKeyword: (keyword: string, nos: number[]) =>
    `'${keyword}' 문구가 ${nos.map((n) => n + '번').join('·')} 상품에 같이 있습니다. 용량을 안 적은 댓글은 확인 필요로 갑니다.`,
  firstSync: '등록했습니다. 댓글을 곧 자동으로 가져옵니다.',
  syncing: '댓글을 가져오는 중입니다. 밴드 규칙상 호출 사이에 몇 초씩 기다립니다.',
  syncDone: (r: { fetched: number; newComments: number; ordersCreated: number; ordersChanged: number; ordersCancelled: number }) =>
    `댓글 ${r.fetched}개 확인 (새 댓글 ${r.newComments}개) · 새 주문 ${r.ordersCreated}건 · 바뀐 주문 ${r.ordersChanged}건 · 취소 ${r.ordersCancelled}건`,
  confirmClose: '공구를 마감할까요? 마감하면 댓글을 더 가져오지 않습니다. 입금 대조·수령 체크는 계속 할 수 있습니다.',
  confirmDelete: (title: string) =>
    `"${title}" 공구를 지울까요?\n\n댓글 원문·주문·입금 확정·확인 댓글 기록이 모두 지워지고 되돌릴 수 없습니다. 밴드의 글과 댓글은 지워지지 않습니다.`,
  confirmPurge: '댓글 원문을 지울까요?\n\n집계된 주문·입금·수령 기록은 남습니다. 지운 뒤에는 댓글을 다시 가져오지 않고 공구를 다시 열 수 없습니다.',
  purgeHelp: '밴드 약관의 "저장 금지" 조항 때문에 공구가 끝나면 댓글 원문을 지우는 것을 권합니다.',
  reviewBanner: (count: number) => `확인이 필요한 댓글이 ${count}개 있습니다. [댓글] 탭에서 상품·수량을 정해 주세요.`,
  mismatchBanner: (count: number) => `댓글 합계와 다른 주문이 ${count}건 있습니다. 주문을 펼쳐 확인해 주세요.`,
  replyBanner: (count: number) => `보내기 전 확인 댓글이 ${count}개 있습니다. [확인 댓글] 탭에서 보내 주세요.`,
  closeAtHelp: '이 시각이 지나면 자동으로 마감되고 댓글을 더 가져오지 않습니다. 비워 두면 직접 마감할 때까지 가져옵니다.',
}
