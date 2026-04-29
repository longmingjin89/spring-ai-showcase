import type { Metadata } from 'next'

export const metadata: Metadata = {
  title: 'Spring AI Showcase',
  description: 'Enterprise-grade multi-domain AI platform demo',
}

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body style={{
        margin: 0, padding: 0,
        background: '#0a0f1e',
        color: '#f1f5f9',
        fontFamily: '-apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
        minHeight: '100vh',
      }}>
        {children}
      </body>
    </html>
  )
}
