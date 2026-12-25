let context = null

/** 播放一声短音；浏览器要求先有点击，所以第一次调用应来自用户操作 */
export function audioContext() {
  context ??= new (window.AudioContext || window.webkitAudioContext)()
  if (context.state === 'suspended') context.resume()
  return context
}

export function beep({ frequency = 880, duration = 0.12, at = 0, volume = 0.25 } = {}) {
  const audio = audioContext()
  const start = Math.max(at, audio.currentTime)
  const oscillator = audio.createOscillator()
  const gain = audio.createGain()
  oscillator.frequency.value = frequency
  gain.gain.setValueAtTime(volume, start)
  gain.gain.exponentialRampToValueAtTime(0.0001, start + duration)
  oscillator.connect(gain).connect(audio.destination)
  oscillator.start(start)
  oscillator.stop(start + duration)
}
