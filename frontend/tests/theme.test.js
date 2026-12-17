import test from "node:test";
import assert from "node:assert/strict";
import { resolveTheme } from "../src/theme/resolveTheme.js";

test("a saved choice wins over the system preference", () => {
  assert.equal(resolveTheme("light", true), "light");
  assert.equal(resolveTheme("dark", false), "dark");
});
test("first-time visitors follow the system preference", () => {
  assert.equal(resolveTheme(null, true), "dark");
  assert.equal(resolveTheme(null, false), "light");
  assert.equal(resolveTheme("junk", true), "dark");
});
