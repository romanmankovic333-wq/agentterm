import { expect, test } from 'vitest'
import {
  eventStreamUrl,
  messageText,
  sessionListUrl,
  sessionMessagesUrl,
  sessionPromptUrl,
} from './api'

test('session list url asks for a page of sessions', () => {
  expect(sessionListUrl()).toBe('/api/session?limit=50')
})

test('session urls encode the session id', () => {
  expect(sessionMessagesUrl('ses a/b')).toBe('/api/session/ses%20a%2Fb/message')
  expect(sessionPromptUrl('ses a/b')).toBe('/api/session/ses%20a%2Fb/prompt')
})

test('event stream url is the events endpoint', () => {
  expect(eventStreamUrl()).toBe('/api/event')
})

test('message text joins only text parts', () => {
  const message = {
    id: 'msg_1',
    type: 'assistant',
    content: [
      { type: 'reasoning', text: 'hidden' },
      { type: 'text', text: 'Привет' },
      { type: 'tool', name: 'shell' },
      { type: 'text', text: 'мир' },
    ],
  }
  expect(messageText(message)).toBe('Привет\nмир')
})
