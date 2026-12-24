import { describe, expect, it } from 'vitest'
import { moonIllumination, moonPath, moonPhase } from './moonPhase'

// 参考时刻（UTC）来自公开天文历
const distance = (phase, target) => {
  const diff = Math.abs(phase - target)
  return Math.min(diff, 1 - diff)
}

describe('moonPhase', () => {
  it.each([
    ['2024-01-25T17:54:00Z', 0.5],
    ['2024-04-08T18:21:00Z', 0],
    ['2025-03-14T06:55:00Z', 0.5],
    ['2025-09-21T19:54:00Z', 0],
    ['2026-08-12T17:37:00Z', 0],
    ['2026-12-24T01:28:00Z', 0.5],
  ])('%s 的月相误差不超过约一小时', (time, expected) => {
    // 一小时约为朔望月的 0.0014
    expect(distance(moonPhase(new Date(time)), expected)).toBeLessThan(0.002)
  })

  it('新月不发光，满月全亮，上弦一半', () => {
    expect(moonIllumination(0)).toBeCloseTo(0)
    expect(moonIllumination(0.25)).toBeCloseTo(0.5)
    expect(moonIllumination(0.5)).toBeCloseTo(1)
  })

  it('路径始终闭合，不含 NaN', () => {
    for (let phase = 0; phase < 1; phase += 0.05) {
      const path = moonPath(phase, 10, 12)
      expect(path).toMatch(/^M12 2A.*Z$/)
      expect(path).not.toContain('NaN')
    }
  })
})
