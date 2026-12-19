import { describe, expect, it } from 'vitest'
import { bestText, pace } from './format'

describe('formatação', () => {
  it('ritmo em minutos e segundos', () => {
    expect(pace(360)).toBe('6:00/km')
    expect(pace(340)).toBe('5:40/km')
  })
  it('arredonda antes de separar minutos e segundos', () => {
    expect(pace(359.6)).toBe('6:00/km')
    expect(pace(299.5)).toBe('5:00/km')
  })
  it('recordes com a unidade certa', () => {
    expect(bestText({ metric: 'RUN_LONGEST', subject: 'corrida', value: 5000 })).toBe('5.00 km')
    expect(bestText({ metric: 'MAX_LOAD', subject: 'agachamento', value: 100 })).toBe('100 kg')
  })
})
