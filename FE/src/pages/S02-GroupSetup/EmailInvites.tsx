import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '@/api/client'
import { Button, FormField, InlineError, Input, useToast } from '@/components'
import { useMembers } from '@/api/groups'

type Invitation = { id: string; email: string; status: string }
const labels: Record<string,string> = { PENDING: 'Đang chờ', ACCEPTED: 'Đã chấp nhận', DECLINED: 'Đã từ chối', EXPIRED: 'Hết hạn', REVOKED: 'Đã hủy' }

export function EmailInvites({ groupId }: { groupId: string }) {
  const [email, setEmail] = useState('')
  const client = useQueryClient()
  const toast = useToast()
  const members = useMembers(groupId)
  const url = `/groups/${groupId}/invitations`
  const invites = useQuery({ queryKey: [url], queryFn: () => api.get<Invitation[]>(url) })
  const refresh = () => client.invalidateQueries({ queryKey: [url] })
  const send = useMutation({
    mutationFn: () => api.post<void>(url, { email: email.trim() }),
    onSuccess: () => { setEmail(''); toast.success('Đã gửi lời mời.'); void refresh() },
  })
  const revoke = useMutation({ mutationFn: (id: string) => api.delete<void>(url + '/' + id), onSuccess: refresh })
  return <section>
    <h3>Thành viên</h3>
    <ul>{members.data?.map(member => <li key={member.userId}>{member.name} · {member.role}</li>)}</ul>
    <form onSubmit={event => { event.preventDefault(); send.mutate() }}>
      <FormField label="Email người được mời"><Input required type="email" maxLength={254} value={email} onChange={event => setEmail(event.target.value)} /></FormField>
      <Button type="submit" loading={send.isPending}>Gửi lời mời</Button>
    </form>
    <h3>Lời mời</h3>
    {invites.data?.length === 0 && <p>Chưa có lời mời.</p>}
    <ul>{invites.data?.map(invite => <li key={invite.id}>{invite.email} · {labels[invite.status]}
      {invite.status === 'PENDING' && <Button variant="secondary" disabled={revoke.isPending} onClick={() => revoke.mutate(invite.id)}>Hủy lời mời</Button>}
    </li>)}</ul>
    {(send.error || revoke.error || invites.error || members.error) && <InlineError error={send.error || revoke.error || invites.error || members.error} />}
  </section>
}
