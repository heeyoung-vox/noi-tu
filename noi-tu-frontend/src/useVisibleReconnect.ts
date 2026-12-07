import type { Client } from '@stomp/stompjs'
import { useEffect, useRef, type RefObject } from 'react'

/**
 * Phones pause background tabs, so the socket may be dead when the player comes back. On every return to the page:
 * restart the STOMP client if it is not active, and ask the server for the current state if it is connected.
 * (A client that is active but still reconnecting asks for the state itself in onConnect.)
 */
export function useVisibleReconnect(client: RefObject<Client | null>, requestState: () => void) {
  const request = useRef(requestState)
  useEffect(() => {
    request.current = requestState
  }, [requestState])

  useEffect(() => {
    const onVisible = () => {
      if (document.visibilityState !== 'visible') return
      const stomp = client.current
      if (!stomp) return
      if (stomp.connected) request.current()
      else if (!stomp.active) stomp.activate()
    }
    document.addEventListener('visibilitychange', onVisible)
    return () => document.removeEventListener('visibilitychange', onVisible)
  }, [client])
}
