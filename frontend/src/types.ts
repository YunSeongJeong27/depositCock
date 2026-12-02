// 서버 응답 모양 (backend 의 *Dtos.java 와 같게 유지)

export type GroupBuyStatus = 'OPEN' | 'CLOSED'

export interface BandInfo { bandKey: string; name: string; coverUrl: string | null; memberCount: number | null }

export interface PostView {
  postKey: string
  bandKey: string
  title: string
  summary: string
  authorName: string | null
  commentCount: number | null
  createdAt: string | null
  /** 이 글로 이미 등록한 공구 */
  registeredGroupBuyId: number | null
}

export interface Product {
  id: number
  no: number
  name: string
  sizeText: string | null
  sizeRecognized: boolean
  displayName: string
  unitPrice: number
  stockLimit: number | null
  ordered: number
  remaining: number | null
  keywords: string[]
}

export interface GroupBuy {
  id: number
  title: string
  bandKey: string
  bandName: string | null
  postKey: string
  postSummary: string | null
  postCreatedAt: string | null
  status: GroupBuyStatus
  statusLabel: string
  closeAt: string | null
  numberKeywords: boolean
  bankName: string | null
  accountNumber: string | null
  accountHolder: string | null
  adminNames: string | null
  sellerName: string | null
  lastSyncedAt: string | null
  lastSyncTriedAt: string | null
  syncError: string | null
  commentsPurgedAt: string | null
  createdAt: string
  products: Product[]
  keywordNotices: string[]
  guideText: string
}

export interface Dashboard {
  orderCount: number
  totalQuantity: number
  totalAmount: number
  paidCount: number
  unpaidCount: number
  pickedUpCount: number
  refundPendingCount: number
  cancelledCount: number
  /** 판매자가 정해야 하는 댓글 */
  reviewCount: number
  /** 댓글 합계와 다른 주문 (자동으로 안 바꾸는 주문) */
  mismatchCount: number
  pendingReplyCount: number
  commentCount: number
}

export interface GroupBuySummary {
  id: number
  title: string
  bandName: string | null
  status: GroupBuyStatus
  statusLabel: string
  closeAt: string | null
  createdAt: string
  lastSyncedAt: string | null
  lastSyncTriedAt: string | null
  syncError: string | null
  dashboard: Dashboard
}

export type DisplayStatus = 'AWAITING_DEPOSIT' | 'PAID' | 'PICKED_UP' | 'CANCELLED'

export interface ItemView { productId: number; productName: string; quantity: number; unitPrice: number }

/** 입금 확정 1건. manual = 거래내역 없이 직접 확정, cancelledAt 이 있으면 취소된 확정 */
export interface PaymentRecord { depositorName: string; amount: number; manual: boolean; confirmedAt: string; cancelledAt: string | null }

export interface SellerOrder {
  id: number
  orderNo: number
  customerId: number
  /** 밴드 이름 그대로 */
  bandName: string
  nickname: string | null
  unitAddress: string | null
  depositorName: string | null
  memo: string | null
  items: ItemView[]
  totalQuantity: number
  expectedAmount: number
  status: DisplayStatus
  statusLabel: string
  active: boolean
  finished: boolean
  /** 판매자가 직접 고친 주문 (댓글이 바뀌어도 자동으로 안 바뀜) */
  manual: boolean
  autoUpdatable: boolean
  paid: boolean
  paidAt: string | null
  paidDepositorName: string | null
  paidAmount: number | null
  pickedUp: boolean
  pickedUpAt: string | null
  refundRequired: boolean
  refundedAt: string | null
  orderedAt: string
  amountSetAt: string
  updatedAt: string
  cancelledAt: string | null
  cancelledBy: 'COMMENT' | 'SELLER' | null
  payments: PaymentRecord[]
  changes: { summary: string; changedBy: 'COMMENT' | 'SELLER'; changedAt: string }[]
  /** 지금 댓글 합계 */
  commentItems: ItemView[]
  /** 주문과 댓글 합계가 다름 → [댓글대로 맞추기] */
  commentDiffers: boolean
  reviewCount: number
}

export interface GroupBuyDetailResponse { groupBuy: GroupBuy; dashboard: Dashboard; orders: SellerOrder[] }

export interface SyncResult {
  fetched: number
  newComments: number
  editedComments: number
  removedComments: number
  ordersCreated: number
  ordersChanged: number
  ordersCancelled: number
}

export type ParseType = 'ORDER' | 'CANCEL' | 'NOT_ORDER' | 'REVIEW'

export interface CommentView {
  id: number
  authorName: string
  content: string
  commentedAt: string
  /** 집계에서 뺀 이유 (판매자 댓글·관리자 댓글·밴드에서 지워짐) */
  excludedLabel: string | null
  type: ParseType
  typeLabel: string
  items: ItemView[]
  cancelAll: boolean
  cancelProducts: string[]
  memo: string
  reviewReason: string | null
  manual: boolean
  orderNo: number | null
}

export interface ProductOption { id: number; no: number; displayName: string; unitPrice: number }

export interface CommentsResponse {
  comments: CommentView[]
  reviewCount: number
  products: ProductOption[]
  lastSyncedAt: string | null
  syncError: string | null
  purged: boolean
}

export type ReplyKind = 'ORDER' | 'CANCEL' | 'PAID'
export type ReplyStatus = 'DRAFT' | 'QUEUED' | 'SENT' | 'FAILED' | 'SKIPPED'

export interface ReplyView {
  id: number
  kind: ReplyKind
  kindLabel: string
  status: ReplyStatus
  statusLabel: string
  customerName: string
  orderNo: number | null
  body: string
  edited: boolean
  error: string | null
  createdAt: string
  queuedAt: string | null
  sentAt: string | null
  canRemove: boolean
  removedAt: string | null
}

export interface RepliesResponse { pending: ReplyView[]; sending: ReplyView[]; done: ReplyView[]; bandConnected: boolean }

export interface AppSettings {
  bandConnected: boolean
  tokenMasked: string | null
  bandUserName: string | null
  syncIntervalSeconds: number
  callIntervalSeconds: number
  replyOrderEnabled: boolean
  replyOrderTemplate: string
  replyCancelEnabled: boolean
  replyCancelTemplate: string
  replyPaidEnabled: boolean
  replyPaidTemplate: string
  replyOrderPreview: string
  replyCancelPreview: string
  replyPaidPreview: string
}

export interface AppInfo { version: string; dataDir: string; desktop: boolean }

// ---------- 입금 대조 (v1 그대로) ----------

export interface ColumnMapping { dateColumn: string | null; nameColumn: string | null; amountColumn: string | null; typeColumn: string | null }

export interface DepositLine { rowNo: number; name: string; amount: number; dateText: string | null; depositedAt: string | null }

export interface ParsedStatement {
  mapping: ColumnMapping
  autoDetected: boolean
  headerRowNo: number
  headers: string[]
  columnOptions: string[]
  preview: string[][]
  deposits: DepositLine[]
  skippedRows: number
  excludedRows: number
  message: string | null
  accountNumber: string | null
}

export interface AccountCheckView { statementAccount: string | null; check: 'SAME' | 'DIFFERENT' | 'UNKNOWN'; notice: string | null }

export type StatementType = 'PDF' | 'EXCEL'
export const STATEMENT_TYPE_LABEL: Record<StatementType, string> = { PDF: 'PDF', EXCEL: '엑셀' }

export interface PreviewResponse { parsed: ParsedStatement; duplicateCount: number; bankName: string; fileType: StatementType; account: AccountCheckView }

export interface UploadResponse {
  uploadId: number | null
  savedCount: number
  duplicateCount: number
  parsed: ParsedStatement
  bankName: string
  fileType: StatementType
  account: AccountCheckView
}

export interface OrderBrief {
  orderId: number
  orderNo: number
  depositorName: string | null
  nickname: string | null
  /** 밴드 이름 그대로 */
  bandName: string
  expectedAmount: number
  orderedAt: string
  groupBuyId: number
  groupBuyTitle: string
}

export type MatchStatus = 'MATCHED' | 'SUGGESTED' | 'AMBIGUOUS' | 'UNRELATED'

export interface MatchRow {
  rowId: number
  rowNo: number
  depositorName: string
  amount: number
  datetimeText: string | null
  status: MatchStatus
  statusLabel: string
  order: OrderBrief | null
  evidence: string | null
  amountDiff: number
  candidates: { order: OrderBrief; evidence: string; amountDiff: number }[]
  note: string | null
  refundCheckOrderId: number | null
  linkOrderId: number | null
  checkNote: string | null
  timeNote: string | null
}

export interface HandledRow { rowId: number; depositorName: string; amount: number; datetimeText: string | null; handledAt: string }

export interface UploadSummary { id: number; source: 'EXCEL' | 'CSV' | 'PDF' | 'SCREENSHOT'; fileName: string | null; uploadedAt: string; rowCount: number; usedCount: number }

export interface MatchResponse {
  uploads: UploadSummary[]
  rows: MatchRow[]
  unpaid: OrderBrief[]
  openOrders: OrderBrief[]
  used: { rowId: number | null; depositorName: string; amount: number; datetimeText: string | null; orderId: number; orderNo: number; order: OrderBrief | null; manual: boolean }[]
  manualOrders: OrderBrief[]
  handled: HandledRow[]
  otherRows: MatchRow[]
  sharedGroupBuys: string[]
  bankName: string
  matchedCount: number
  suggestedCount: number
  ambiguousCount: number
  unrelatedCount: number
}

export interface BankHeaderValues { nameColumn: string; amountColumn: string; dateColumn: string; accountLabel: string | null; typeColumn: string | null }

export interface BankHeaderView {
  bankName: string
  fileType: StatementType
  values: BankHeaderValues
  source: 'SYSTEM' | 'CHANGED' | 'CUSTOM'
  defaultBank: boolean
  original: BankHeaderValues | null
}
