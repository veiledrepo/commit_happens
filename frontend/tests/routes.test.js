import test from "node:test";
import assert from "node:assert/strict";
import { activeKey, NAV, navItem } from "../src/routes.js";
import { MODULES } from "../src/modules/index.js";

test("activeKey maps URL paths to navigation keys", () => {
  assert.equal(activeKey("/tracker/5"), "tracker");
  assert.equal(activeKey("/m/orders"), "m/orders");
  assert.equal(activeKey("/"), "dashboard");
});
test("every module gets a sidebar entry automatically", () => {
  for (const m of MODULES) assert.ok(navItem(`m/${m.key}`), m.key);
  assert.equal(new Set(NAV.map((n) => n.key)).size, NAV.length);
});
