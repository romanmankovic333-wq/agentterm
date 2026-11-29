export type Session = {
  id: string
  title: string
  location?: { directory?: string }
  time?: { updated?: number }
}

export type MessagePart = {
  type: string
  text?: string
  name?: string
}

export type Message = {
  id: string
  type: string
  content?: MessagePart[]
  time?: { created?: number }
}

export const sessionListUrl = (): string => '/api/session?limit=50'

export const sessionMessagesUrl = (id: string): string =>
  `/api/session/${encodeURIComponent(id)}/message`

export const sessionPromptUrl = (id: string): string =>
  `/api/session/${encodeURIComponent(id)}/prompt`

export const eventStreamUrl = (): string => '/api/event'

export const healthUrl = (): string => '/health'

export function messageText(message: Message): string {
  if (!message.content) return ''
  return message.content
    .filter((part) => part.type === 'text' && part.text)
    .map((part) => part.text)
    .join('\n')
    .trim()
}

export async function fetchJson<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...init,
  })
  if (!response.ok) throw new Error(`${response.status} ${response.statusText}`)
  return (await response.json()) as T
}

export async function listSessions(): Promise<Session[]> {
  const body = await fetchJson<{ data: Session[] }>(sessionListUrl())
  return body.data ?? []
}

export async function listMessages(sessionID: string): Promise<Message[]> {
  const body = await fetchJson<{ data: Message[] }>(sessionMessagesUrl(sessionID))
  return body.data ?? []
}

export async function sendPrompt(sessionID: string, text: string): Promise<void> {
  await fetchJson(sessionPromptUrl(sessionID), {
    method: 'POST',
    body: JSON.stringify({ text }),
  })
}
