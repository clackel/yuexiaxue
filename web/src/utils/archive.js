/** 把按时间倒序的文章按年、月分组：[{ year, count, months: [{ month, items }] }] */
export function groupByMonth(articles) {
  const years = []
  for (const article of articles || []) {
    const date = new Date(String(article.createTime).replace(' ', 'T'))
    if (Number.isNaN(date.getTime())) continue
    let year = years.at(-1)
    if (year?.year !== date.getFullYear()) years.push((year = { year: date.getFullYear(), count: 0, months: [] }))
    let month = year.months.at(-1)
    if (month?.month !== date.getMonth() + 1) year.months.push((month = { month: date.getMonth() + 1, items: [] }))
    month.items.push({ ...article, day: date.getDate() })
    year.count += 1
  }
  return years
}
