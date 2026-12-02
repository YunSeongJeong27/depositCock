import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api, errorMessage } from '../api'
import { ErrorBox } from '../components/Ui'
import type { GroupBuy } from '../types'
import GroupBuyForm, { requestBody, valuesFrom, type GroupBuyFormValues } from './gb/GroupBuyForm'

/** 공구 수정: 저장하면 저장된 댓글로 바로 다시 집계한다 (밴드를 다시 부르지 않음) */
export default function GroupBuyEdit() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [groupBuy, setGroupBuy] = useState<GroupBuy | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    api.get<GroupBuy>(`/api/group-buys/${id}`).then(setGroupBuy).catch((e) => setError(errorMessage(e)))
  }, [id])

  async function save(values: GroupBuyFormValues) {
    await api.put(`/api/group-buys/${id}`, requestBody(values)).catch((e) => { throw new Error(errorMessage(e)) })
    navigate(`/group-buys/${id}`)
  }

  return (
    <div>
      <h1>공구 수정</h1>
      {groupBuy && <p className="muted small">{groupBuy.bandName} · 밴드 글은 바꿀 수 없습니다</p>}
      <ErrorBox message={error} />
      {groupBuy && <GroupBuyForm initial={valuesFrom(groupBuy)} submitLabel="저장" onSubmit={save} onCancel={() => navigate(`/group-buys/${id}`)} />}
    </div>
  )
}
