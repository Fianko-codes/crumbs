import { handle } from '../lib/proxy.mjs'

// Only GET is exported, so every other method is refused before it reaches the proxy.
export function GET(request) {
  return handle(request)
}
