const VN = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  hour: "2-digit",
  minute: "2-digit",
  day: "2-digit",
  month: "2-digit",
  hourCycle: "h23",
});

/** Giờ Việt Nam dạng "HH:mm dd/MM", làm tròn lên phút (khớp backend IngestTexts.vnTime, US-24). */
export function formatVnTime(iso: string): string {
  const ms = Math.ceil(Date.parse(iso) / 60_000) * 60_000;
  const parts = Object.fromEntries(VN.formatToParts(new Date(ms)).map((p) => [p.type, p.value]));
  return `${parts.hour}:${parts.minute} ${parts.day}/${parts.month}`;
}
