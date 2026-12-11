import assert from "node:assert/strict";
import test from "node:test";
import { serializeCsv } from "../src/lib/report-csv.mjs";

test("serializes cells with commas, quotes, and line breaks", () => {
  assert.equal(
    serializeCsv(["Name", "Notes"], [["Pump, A", 'Needs "review"\nsoon']]),
    '"Name","Notes"\r\n"Pump, A","Needs ""review""\nsoon"',
  );
});

test("prefixes spreadsheet formula characters to prevent formula injection", () => {
  assert.equal(
    serializeCsv(["Value"], [["=1+1"], ["+SUM(A1:A2)"], ["-2"], ["@cmd"], ["\tvalue"]]),
    '"Value"\r\n"\u0027=1+1"\r\n"\u0027+SUM(A1:A2)"\r\n"\u0027-2"\r\n"\u0027@cmd"\r\n"\u0027\tvalue"',
  );
});

test("serializes null cells as empty strings", () => {
  assert.equal(serializeCsv(["Optional"], [[null]]), '"Optional"\r\n""');
});
