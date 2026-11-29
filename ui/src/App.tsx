import { createSignal, For, onCleanup, onMount, Show } from 'solid-js'
import {
  eventStreamUrl,
  listMessages,
  listSessions,
  messageText,
  type Message,
  type Session,
  sendPrompt,
} from './api'

export default function App() {
  const [sessions, setSessions] = createSignal<Session[]>([])
  const [current, setCurrent] = createSignal<Session | null>(null)
  const [messages, setMessages] = createSignal<Message[]>([])
  const [draft, setDraft] = createSignal('')
  const [error, setError] = createSignal('')

  async function refreshSessions() {
    try {
      setSessions(await listSessions())
      setError('')
    } catch (e) {
      setError(`Не удалось получить сессии: ${e}`)
    }
  }

  async function openSession(session: Session) {
    setCurrent(session)
    try {
      setMessages(await listMessages(session.id))
    } catch (e) {
      setError(`Не удалось получить сообщения: ${e}`)
    }
  }

  async function submit(event: Event) {
    event.preventDefault()
    const session = current()
    const text = draft().trim()
    if (!session || !text) return
    setDraft('')
    try {
      await sendPrompt(session.id, text)
      setMessages(await listMessages(session.id))
    } catch (e) {
      setError(`Не удалось отправить сообщение: ${e}`)
    }
  }

  onMount(() => {
    refreshSessions()
    let timer: number | undefined
    const events = new EventSource(eventStreamUrl())
    const refresh = () => {
      clearTimeout(timer)
      timer = window.setTimeout(async () => {
        const session = current()
        if (session) setMessages(await listMessages(session.id))
        refreshSessions()
      }, 300)
    }
    events.onmessage = refresh
    events.onerror = () => {
      // EventSource reconnects on its own; reload once it is back.
      refresh()
    }
    onCleanup(() => {
      clearTimeout(timer)
      events.close()
    })
  })

  return (
    <div class="app">
      <header>
        <Show
          when={current()}
          fallback={<h1>AgentTerm</h1>}
        >
          <button class="back" onClick={() => setCurrent(null)}>
            ←
          </button>
          <h1>{current()!.title}</h1>
        </Show>
      </header>

      <Show when={error()}>
        <p class="error">{error()}</p>
      </Show>

      <main>
        <Show
          when={current()}
          fallback={
            <ul class="sessions">
              <For each={sessions()} fallback={<li class="empty">Сессий пока нет</li>}>
                {(session) => (
                  <li>
                    <button onClick={() => openSession(session)}>
                      <span class="title">{session.title}</span>
                      <span class="dir">{session.location?.directory ?? ''}</span>
                    </button>
                  </li>
                )}
              </For>
            </ul>
          }
        >
          <ul class="messages">
            <For each={messages()} fallback={<li class="empty">Пусто</li>}>
              {(message) => (
                <li class={message.type}>
                  <div class="text">{messageText(message)}</div>
                </li>
              )}
            </For>
          </ul>
        </Show>
      </main>

      <Show when={current()}>
        <form class="composer" onSubmit={submit}>
          <textarea
            value={draft()}
            onInput={(e) => setDraft(e.currentTarget.value)}
            placeholder="Сообщение агенту…"
            rows={2}
          />
          <button type="submit">Отправить</button>
        </form>
      </Show>
    </div>
  )
}
