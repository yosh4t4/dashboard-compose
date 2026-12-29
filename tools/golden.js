// Writes the answers of the WebView version's calendar reader for random events, as test data for the Kotlin one.
// Usage: node tools/golden.js <folder of the WebView version> > app/src/test/resources/ics-golden.json
process.env.TZ = 'Asia/Tokyo';
const { ICS } = require(require('path').resolve(process.argv[2], 'assets/ics.js'));
let seed = 7; const rnd = n => { seed = (seed * 1103515245 + 12345) % 2147483648; return Math.floor(seed / 2147483648 * n); }, pick = a => a[rnd(a.length)];
const p2 = n => String(n).padStart(2, '0'), D = ['SU', 'MO', 'TU', 'WE', 'TH', 'FR', 'SA'], some = (a, n) => [...new Set(Array.from({ length: 1 + rnd(n) }, () => pick(a)))].join(',');
const range = (a, b) => Array.from({ length: b - a + 1 }, (_, i) => a + i), cases = [];
for (let i = 0; i < 1500; i++) {
  const day = '20' + pick([20, 24, 25, 26]) + p2(1 + rnd(12)) + p2(1 + rnd(28)), allDay = rnd(3) === 0, zone = pick(['', 'Z', 'Asia/Tokyo', 'America/New_York', 'Europe/London', 'Tokyo Standard Time', 'Nowhere/Else']);
  const clock = 'T' + p2(pick([0, 5, 6, 9, 13, 18, 23])) + pick(['00', '30']) + '00', p = allDay ? ';VALUE=DATE' : zone && zone !== 'Z' ? ';TZID=' + zone : '', v = d => allDay ? d : d + clock + (zone === 'Z' ? 'Z' : '');
  const L = ['UID:a', 'SUMMARY:予定\\, ' + i, 'DTSTART' + p + ':' + v(day)];
  if (rnd(3)) L.push('DURATION:' + (allDay ? 'P' + (1 + rnd(3)) + 'D' : pick(['PT1H', 'PT45M', 'P1DT2H'])));
  const f = pick(['DAILY', 'WEEKLY', 'WEEKLY', 'MONTHLY', 'MONTHLY', 'YEARLY', '']);
  if (f) {
    const r = ['FREQ=' + f]; if (rnd(2)) r.push('INTERVAL=' + (1 + rnd(4)));
    if (f === 'WEEKLY' && rnd(2)) r.push('BYDAY=' + some(D, 3)); if (f === 'WEEKLY' && !rnd(3)) r.push('WKST=' + pick(D)); if (f === 'DAILY' && !rnd(3)) r.push('BYDAY=' + some(D, 4));
    if (f === 'MONTHLY' || f === 'YEARLY') { const k = rnd(4); if (k === 1) r.push('BYDAY=' + pick([1, 2, 3, 4, 5, -1, -2]) + pick(D)); if (k === 2) r.push('BYMONTHDAY=' + some([1, 5, 15, 29, 30, 31, -1, -3], 2)); if (k === 3) r.push('BYDAY=' + some(D, 4), 'BYSETPOS=' + pick([1, 2, -1])); }
    if (!rnd(4)) r.push('BYMONTH=' + some(range(1, 12), 4)); const e = rnd(4); if (e === 0) r.push('COUNT=' + (1 + rnd(40))); if (e === 1) r.push('UNTIL=' + pick(['20261231', '20270115T000000Z', '20260610T093000']));
    L.push('RRULE:' + r.join(';')); if (!rnd(3)) L.push('EXDATE' + p + ':' + range(1, 6).map(() => v('2026' + p2(1 + rnd(12)) + p2(1 + rnd(28)))).join(','));
  }
  let body = 'BEGIN:VEVENT\r\n' + L.join('\r\n') + '\r\nEND:VEVENT\r\n'; const from = Date.UTC(2026, rnd(12), 1 + rnd(28)) - 9 * 3600000, to = from + pick([1, 7, 60]) * 86400000;
  const hits = ICS.expand(ICS.parse('BEGIN:VCALENDAR\r\n' + body + 'END:VCALENDAR'), from, to);
  if (f && hits.length > 1 && !rnd(2)) { const t = new Date(hits[1].start + 9 * 3600000).toISOString().replace(/[-:]|\.000Z/g, ''); body += 'BEGIN:VEVENT\r\nUID:a\r\nSUMMARY:移動\r\nRECURRENCE-ID' + (allDay ? ';VALUE=DATE:' + t.slice(0, 8) : ';TZID=Asia/Tokyo:' + t) + '\r\nDTSTART:20260715T010000Z\r\nEND:VEVENT\r\n'; }
  const ics = 'BEGIN:VCALENDAR\r\n' + body + 'END:VCALENDAR'; cases.push({ ics, from, to, want: ICS.expand(ICS.parse(ics), from, to).map(e => [e.start, e.end, e.allDay, e.title].join('|')) });
}
console.log('[\n' + cases.map(c => JSON.stringify(c)).join(',\n') + '\n]');
