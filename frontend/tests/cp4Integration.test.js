import test from "node:test";
import assert from "node:assert/strict";
import { adaptMonitoring, approveRecommendation } from "../src/services/monitoringService.js";
import { adaptServerRoute } from "../src/services/routeOptimizerService.js";
import { alertHref, countAlerts } from "../src/lib/alerts.js";
const timestamp = "2026-12-18T05:30:00Z";
const fixture = () => ({
  forecast: [{productId:3,sku:"PAP-1",name:"Paper",unit:"reams",onHand:100,available:70,reserved:30,dailyUse:30,
    leadTimeDays:4,incoming:20,daysOfCover:2.33,stockoutDay:2,stockoutDate:"2026-12-20",risk:"CRITICAL",reorderPoint:180,projection:[{day:0,date:"2026-12-18",stock:70}]}],
  inventory: [{id:3,inbound:[{shipmentId:9,quantity:20,etaDays:1}]}], shipments: [{id:9,type:"INBOUND",status:"DELAYED",productId:3}],
  status:{enabled:true,intervalMs:30000,lastRun:{status:"SUCCESS",finishedAt:timestamp}},
  alerts:[{id:1,type:"STOCKOUT_RISK",severity:"CRITICAL",entityType:"PRODUCT",entityId:3,status:"OPEN",message:"Shortage predicted",firstSeenAt:timestamp},
    {id:2,type:"ORDER_OVERDUE",severity:"HIGH",entityType:"ORDER",entityId:99,reference:"SO-99",status:"OPEN",message:"Overdue",firstSeenAt:timestamp},
    {id:3,type:"STOCKOUT_RISK",status:"RESOLVED"}],
  recommendations:[{id:7,productId:3,status:"PENDING",supplierId:2,supplierName:"Supplier",quantity:222,deadlineDays:2,estimatedDeliveryDays:4}]
});
test("live monitoring uses server forecast, stable IDs and recommendations, not demo math", () => {
  const v=adaptMonitoring(fixture());
  assert.equal(v.items[0].daysOfCover,2.33);
  assert.equal(v.items[0].projection[0].stock,70);
  assert.equal(v.items[0].monitoringRecommendation.quantity,222);
  assert.equal(v.alerts[0].rec.approvalId,7);
  assert.equal(v.alerts[0].id,"1");
  assert.equal(v.alerts[1].item,undefined);
  assert.equal(alertHref(v.alerts[1]),"#/inventory?alert=2");
  assert.deepEqual(countAlerts(v.alerts),{critical:1,warning:1,total:2});
  assert.equal(v.checkedAt,Date.parse(timestamp));
});
test("unknown supplier cannot be approved and approved recommendations disappear", () => {
  const f=fixture();
  f.recommendations[0].supplierId=null;
  const rec=adaptMonitoring(f).items[0].monitoringRecommendation;
  assert.throws(()=>approveRecommendation(rec), /eligible supplier/);
  f.recommendations[0].status="APPROVED";
  assert.equal(adaptMonitoring(f).items[0].monitoringRecommendation,null);
});
test("approval sends only the server recommendation supplier and quantity", async () => {
  const orig=globalThis.fetch;
  try {
    globalThis.fetch=async (url,opt) => {
      assert.match(url,/\/monitoring\/recommendations\/7\/approve$/);
      assert.equal(opt.method,"POST");
      assert.deepEqual(JSON.parse(opt.body),{supplierId:2,quantity:222});
      return new Response(JSON.stringify({status:"APPROVED",purchaseOrderId:12}));
    };
    assert.equal((await approveRecommendation(adaptMonitoring(fixture()).items[0].monitoringRecommendation)).purchaseOrderId,12);
  } finally { globalThis.fetch=orig; }
});
test("route adaptation retains server rank, shortest label, geometry, unknown tolls and exact prices", () => {
  const result=adaptServerRoute({provider:"osrm",sourceId:1,destinationId:2,assumptions:{fuelType:"diesel"},recommendedRouteId:"x",routes:[
    {id:"x",labels:["SHORTEST","CHEAPEST"],totalCost:123.45,tollCost:null,geometry:[[12,77],[13,78]]}
  ]},[{id:1,name:"A"},{id:2,name:"B"}],{sourceId:1,destinationId:2});
  assert.equal(result.routes[0].name,"Route A");
  assert.equal(result.routes[0].totalCost,123.45);
  assert.equal(result.routes[0].tollCost,null);
  assert.equal(result.routes[0].recommended,true);
  assert.deepEqual(result.routes[0].labels,["SHORTEST","CHEAPEST"]);
  assert.deepEqual(result.routes[0].geometry,[[12,77],[13,78]]);
});
