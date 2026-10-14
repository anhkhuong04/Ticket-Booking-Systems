import { afterEach, expect, it } from 'vitest'
import { cleanup, render } from '@testing-library/react'
import { SignedBar } from './SignedBar'
afterEach(cleanup)
it('plots negative revenue to the left of the same zero baseline as positive revenue', () => {
  const { container, rerender } = render(<SignedBar value={-50} scale={100} />)
  expect(container.querySelector('span:last-child')).toHaveStyle({ right: '50%', width: '25%' })
  rerender(<SignedBar value={50} scale={100} />)
  expect(container.querySelector('span:last-child')).toHaveStyle({ left: '50%', width: '25%' })
})
