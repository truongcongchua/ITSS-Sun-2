import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { fetchMyGroups, queryKeys } from '@/app/shellApi'
import { api } from './client'
import { useIdempotentMutation } from './idempotentMutation'
import type { AcceptInviteResponse, CreateGroupRequest, CreateGroupResponse, ItemsResponse, Member } from './types'

const enc = encodeURIComponent

export const groupKeys = {
  members: (groupId: string) => ['groups', 'members', groupId] as const,
  invite: (groupId: string) => ['groups', 'invite', groupId] as const,
}

/** S01: nhóm của tôi (cùng khóa cache với GroupSwitcher ở khung ứng dụng). */
export function useMyGroups() {
  return useQuery({ queryKey: queryKeys.myGroups, queryFn: ({ signal }) => fetchMyGroups(signal) })
}

/** S02 (tạo): `POST /groups` — khuyến nghị Idempotency-Key, dùng lại khi thử lại cùng nội dung. */
export function useCreateGroup() {
  const queryClient = useQueryClient()
  return useIdempotentMutation<CreateGroupResponse, CreateGroupRequest>({
    mutationFn: (body, idempotencyKey) => api.post<CreateGroupResponse>('/groups', body, { idempotencyKey }),
    onSuccess: (data) => {
      queryClient.setQueryData(queryKeys.group(data.group.id), data.group)
      void queryClient.invalidateQueries({ queryKey: queryKeys.myGroups })
    },
  })
}

/** S02 (tham gia): `POST /invites/{code}/accept`. */
export function useAcceptInvite() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (code: string) => api.post<AcceptInviteResponse>(`/invites/${enc(code)}/accept`),
    onSuccess: ({ group }) => {
      queryClient.setQueryData(queryKeys.group(group.id), group)
      void queryClient.invalidateQueries({ queryKey: queryKeys.myGroups })
    },
  })
}

export function useMembers(groupId: string) {
  return useQuery({
    queryKey: groupKeys.members(groupId),
    queryFn: async ({ signal }) => (await api.get<ItemsResponse<Member>>(`/groups/${enc(groupId)}/members`, { signal })).items,
    enabled: !!groupId,
    staleTime: 60_000,
  })
}

