export function moneyCents(value: string): number {
  if (!/^\d{1,4}(\.\d{1,2})?$/.test(value.trim())) throw new Error('金额最多两位小数，范围0至9999.99元')
  const [whole, decimals = ''] = value.trim().split('.')
  return Number(whole) * 100 + Number(decimals.padEnd(2, '0'))
}
export function allocateCents(total: number, weights: number[]): number[] {
  const sum = weights.reduce((a, b) => a + b, 0)
  if (!total) return weights.map(() => 0)
  if (!sum) throw new Error('餐品金额需大于0')
  const values = weights.map((weight) => Math.floor(total * weight / sum))
  const order = weights.map((weight, index) => ({ index, remainder: total * weight % sum }))
    .sort((a, b) => b.remainder - a.remainder || a.index - b.index)
  const remaining = total - values.reduce((a, b) => a + b, 0)
  for (let i = 0; i < remaining; i++) values[order[i].index]++
  return values
}
