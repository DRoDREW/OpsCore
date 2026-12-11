export function serializeCsv(columns, records) {
  const escapeCell = (value) => {
    const text = value == null ? "" : String(value);
    const safe = /^[=+\-@\t\r]/.test(text) ? `'${text}` : text;
    return `"${safe.replaceAll('"', '""')}"`;
  };
  return [columns, ...records]
    .map((record) => record.map(escapeCell).join(","))
    .join("\r\n");
}
