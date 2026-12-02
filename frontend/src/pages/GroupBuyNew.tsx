import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, dateTime, errorMessage } from '../api'
import { ErrorBox } from '../components/Ui'
import { groupBuyText as T } from '../texts/groupBuy'
import type { BandInfo, GroupBuy, PostView } from '../types'
import GroupBuyForm, { emptyProduct, requestBody, type GroupBuyFormValues } from './gb/GroupBuyForm'

/** 새 공구 등록: ① 밴드 고르기 → ② 공구 글 고르기 → ③ 상품·자동 인식 문구 (13-1·13-5-1) */
export default function GroupBuyNew() {
  const navigate = useNavigate()
  const [bands, setBands] = useState<BandInfo[] | null>(null)
  const [band, setBand] = useState<BandInfo | null>(null)
  const [posts, setPosts] = useState<PostView[]>([])
  const [cursor, setCursor] = useState<string | null>(null)
  const [post, setPost] = useState<PostView | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    setLoading(true)
    api.get<BandInfo[]>('/api/band/bands')
      .then((b) => {
        setBands(b)
        if (b.length === 1) chooseBand(b[0])
      })
      .catch((e) => setError(errorMessage(e)))
      .finally(() => setLoading(false))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  async function loadPosts(b: BandInfo, next: string | null) {
    setLoading(true)
    setError(null)
    try {
      const res = await api.get<{ posts: PostView[]; cursor: string | null }>(
        `/api/band/bands/${encodeURIComponent(b.bandKey)}/posts${next ? `?cursor=${encodeURIComponent(next)}` : ''}`)
      setPosts((prev) => (next ? [...prev, ...res.posts] : res.posts))
      setCursor(res.cursor)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setLoading(false)
    }
  }

  function chooseBand(b: BandInfo) {
    setBand(b)
    setPost(null)
    setPosts([])
    loadPosts(b, null)
  }

  async function create(values: GroupBuyFormValues) {
    if (!band || !post) return
    const created = await api.post<GroupBuy>('/api/group-buys', {
      ...requestBody(values),
      bandKey: band.bandKey,
      bandName: band.name,
      postKey: post.postKey,
      postSummary: post.summary,
      postCreatedAt: post.createdAt,
    }).catch((e) => { throw new Error(errorMessage(e)) })
    navigate(`/group-buys/${created.id}`, { state: { notice: T.firstSync } })
  }

  const initial: GroupBuyFormValues = {
    title: post?.title ?? '', closeAt: '', numberKeywords: true, bankName: '', accountNumber: '', accountHolder: '',
    adminNames: '', products: [emptyProduct()],
  }

  return (
    <div>
      <h1>새 공구 등록</h1>
      <ErrorBox message={error} />

      <div className="card">
        <h3>① 밴드</h3>
        {band ? (
          <div className="row between"><b>{band.name}</b>{bands && bands.length > 1 && <button className="btn small" onClick={() => { setBand(null); setPost(null) }}>다른 밴드</button>}</div>
        ) : (
          <>
            <p className="small muted">{T.chooseBand}</p>
            {loading && !bands && <p className="muted small">{T.bandWait}</p>}
            {bands?.length === 0 && <div className="warn-box">{T.noBands}</div>}
            <div className="row">{bands?.map((b) => <button key={b.bandKey} className="btn" onClick={() => chooseBand(b)}>{b.name}</button>)}</div>
          </>
        )}
      </div>

      {band && (
        <div className="card">
          <h3>② 공구 글</h3>
          {post ? (
            <div className="row between">
              <div><b>{post.title}</b><div className="small muted">{dateTime(post.createdAt)} · 댓글 {post.commentCount ?? '-'}개</div></div>
              <button className="btn small" onClick={() => setPost(null)}>다른 글</button>
            </div>
          ) : (
            <>
              <p className="small muted">{T.choosePost}</p>
              {posts.map((p) => (
                <div key={p.postKey} className="post-pick">
                  <div className="grow">
                    <b>{p.title || '(제목 없음)'}</b>
                    <div className="small muted">{dateTime(p.createdAt)} · 댓글 {p.commentCount ?? '-'}개{p.authorName ? ` · ${p.authorName}` : ''}</div>
                    <div className="small post-summary">{p.summary}</div>
                  </div>
                  {p.registeredGroupBuyId
                    ? <Link className="btn small" to={`/group-buys/${p.registeredGroupBuyId}`}>이미 등록됨</Link>
                    : <button className="btn small primary" onClick={() => setPost(p)}>이 글로 등록</button>}
                </div>
              ))}
              {loading && <p className="muted small">{T.bandWait}</p>}
              {!loading && cursor && <button className="btn mt" onClick={() => loadPosts(band, cursor)}>이전 글 더 보기</button>}
            </>
          )}
        </div>
      )}

      {band && post && (
        <>
          <h3>③ 상품과 자동 인식 문구</h3>
          <GroupBuyForm key={post.postKey} initial={initial} submitLabel="공구 등록" onSubmit={create} onCancel={() => setPost(null)} />
        </>
      )}
    </div>
  )
}
