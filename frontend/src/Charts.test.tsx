import { cleanup, render } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { BarChart, LineChart } from './Charts'

afterEach(cleanup)
const day = (n: number, value: number | null) => ({ date: `2026-12-${String(n).padStart(2, '0')}`, value })

describe('gráficos', () => {
  it('mostram estado vazio, sem inventar dados', () => {
    const bar = render(<BarChart data={[]} label="x" />)
    expect(bar.getByText('Sem dados ainda.')).toBeTruthy()
    cleanup()
    const line = render(<LineChart data={[day(1, null), day(2, null)]} label="x" />)
    expect(line.getByText('Sem dados ainda.')).toBeTruthy()
  })

  it('desenham uma barra para cada valor maior que zero', () => {
    const { container } = render(<BarChart data={[day(1, 5), day(2, 0), day(3, 10)]} label="x" />)
    expect(container.querySelectorAll('rect').length).toBe(2)
  })

  it('quebram a linha onde não há registro', () => {
    const { container } = render(<LineChart data={[day(1, 1), day(2, 2), day(3, null), day(4, 3), day(5, 4)]} label="x" />)
    expect(container.querySelectorAll('polyline').length).toBe(2)
    expect(container.querySelectorAll('circle').length).toBe(4)
  })
})
