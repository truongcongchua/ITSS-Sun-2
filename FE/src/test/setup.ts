import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterEach } from 'vitest'

// Màn hình nạp lười + nhiều file chạy song song: 1 giây mặc định của findBy/waitFor làm test đỏ ngẫu nhiên.
configure({ asyncUtilTimeout: 4000 })

afterEach(() => {
  cleanup()
  localStorage.clear()
  document.body.className = ''
})

// jsdom chưa có scrollTo / matchMedia
window.scrollTo = () => undefined
if (!window.matchMedia) {
  window.matchMedia = (query: string) =>
    ({ matches: false, media: query, addEventListener: () => undefined, removeEventListener: () => undefined }) as unknown as MediaQueryList
}
