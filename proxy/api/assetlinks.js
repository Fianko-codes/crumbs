import links from '../lib/assetlinks.json' with { type: 'json' }

// Digital Asset Links for the app's signing certificate, so a wallet can verify the name it shows.
// Served by a function so the type is the bare "application/json"; a static file gets a charset added.
export function GET() {
  return new Response(JSON.stringify(links), {
    headers: { 'content-type': 'application/json', 'cache-control': 'public, max-age=300' },
  })
}
