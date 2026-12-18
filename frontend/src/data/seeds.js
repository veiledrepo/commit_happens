// MOCK DATA ONLY. Used when VITE_USE_MOCK=true. Delete a seed once its backend endpoint exists.
export const products = [
  { id: 1, sku: "PAP-A4-001", name: "A4 Paper Ream", category: "Paper", price: 280, available: 220, reserved: 40, incoming: 500, reorderLevel: 150, location: "A-01", unit: "reams" },
  { id: 2, sku: "TON-BLK-002", name: "Printer Toner", category: "Printing", price: 3200, available: 30, reserved: 5, incoming: 0, reorderLevel: 25, location: "B-03" },
  { id: 3, sku: "LGL-PAD-003", name: "Legal Pads", category: "Stationery", price: 90, available: 230, reserved: 60, incoming: 0, reorderLevel: 200, location: "A-04" },
  { id: 4, sku: "CRD-STK-004", name: "Cardstock", category: "Paper", price: 150, available: 300, reserved: 0, incoming: 0, reorderLevel: 120, location: "A-02" },
  { id: 5, sku: "ENV-STD-005", name: "Envelopes", category: "Stationery", price: 120, available: 1200, reserved: 0, incoming: 0, reorderLevel: 400, location: "C-01" },
  { id: 6, sku: "PHO-GLS-007", name: "Glossy Photo Paper", category: "Paper", price: 450, available: 0, reserved: 0, incoming: 300, reorderLevel: 100, location: "A-06" },
];
export const customers = [
  { id: 1, name: "Acme Textiles Pvt Ltd", contact: "Ravi Menon", email: "ravi@acmetex.example", phone: "+91 98450 11001", city: "Bengaluru", status: "Active" },
  { id: 2, name: "Kaveri Legal Associates", contact: "Anita Rao", email: "anita@kaveri.example", phone: "+91 98450 11002", city: "Mysuru", status: "Active" },
  { id: 3, name: "Deccan Logistics", contact: "S. Hegde", email: "ops@deccan.example", phone: "+91 98450 11003", city: "Hubballi", status: "On hold" },
];
export const orders = [
  { id: 1, number: "SO-2001", customerId: 1, productId: 1, quantity: 40, status: "Dispatched", date: "2026-12-12" },
  { id: 2, number: "SO-2002", customerId: 2, productId: 3, quantity: 60, status: "Processing", date: "2026-12-15" },
  { id: 3, number: "SO-2003", customerId: 3, productId: 2, quantity: 50, status: "Received", date: "2026-12-17" },
  { id: 4, number: "SO-2004", customerId: 1, productId: 5, quantity: 200, status: "Received", date: "2026-12-18" },
];
export const suppliers = [
  { id: 1, name: "Demo Paper Supplier", contact: "P. Kulkarni", phone: "+91 98220 55001", city: "Pune", leadTimeDays: 4, onTimeRate: 92, status: "Active" },
  { id: 2, name: "InkWell Imports", contact: "M. Shah", phone: "+91 98220 55002", city: "Mumbai", leadTimeDays: 6, onTimeRate: 78, status: "Active" },
  { id: 3, name: "Deccan Paper Mills", contact: "R. Patil", phone: "+91 98220 55003", city: "Hubballi", leadTimeDays: 3, onTimeRate: 62, status: "Active" },
  { id: 4, name: "Kaveri Stationery Co.", contact: "A. Gowda", phone: "+91 98220 55004", city: "Mysuru", leadTimeDays: 7, onTimeRate: 96, status: "Active" },
];
// Which supplier can supply which product, with their track record for it. productId matches the
// inventory/catalog product ids. MOCK ONLY: the backend answers this from purchase_orders (see SUPPLIER_RELIABILITY.md).
//   onTimeRate / fillRate in %, orders = purchase orders the rates are based on.
export const supplierProducts = [
  { supplierId: 1, productId: 1, leadTimeDays: 4, onTimeRate: 94, fillRate: 97, completionRate: 94, maxOrderQuantity: 1000, orders: 18 },
  { supplierId: 1, productId: 3, leadTimeDays: 5, onTimeRate: 91, fillRate: 96, completionRate: 94, maxOrderQuantity: 1000, orders: 12 },
  { supplierId: 1, productId: 4, leadTimeDays: 6, onTimeRate: 90, fillRate: 95, completionRate: 94, maxOrderQuantity: 1000, orders: 9 },
  { supplierId: 1, productId: 6, leadTimeDays: 6, onTimeRate: 93, fillRate: 98, completionRate: 94, maxOrderQuantity: 1000, orders: 7 },
  { supplierId: 1, productId: 7, leadTimeDays: 5, onTimeRate: 89, fillRate: 94, completionRate: 94, maxOrderQuantity: 1000, orders: 5 },
  { supplierId: 2, productId: 2, leadTimeDays: 6, onTimeRate: 80, fillRate: 90, completionRate: 82, maxOrderQuantity: 1000, orders: 10 },
  { supplierId: 2, productId: 5, leadTimeDays: 5, onTimeRate: 76, fillRate: 88, completionRate: 82, maxOrderQuantity: 1000, orders: 8 },
  { supplierId: 2, productId: 7, leadTimeDays: 7, onTimeRate: 74, fillRate: 85, completionRate: 82, maxOrderQuantity: 1000, orders: 6 },
  { supplierId: 2, productId: 8, leadTimeDays: 4, onTimeRate: 79, fillRate: 92, completionRate: 82, maxOrderQuantity: 1000, orders: 11 },
  { supplierId: 3, productId: 1, leadTimeDays: 3, onTimeRate: 62, fillRate: 78, completionRate: 65, maxOrderQuantity: 1000, orders: 9 },
  { supplierId: 3, productId: 3, leadTimeDays: 3, onTimeRate: 58, fillRate: 74, completionRate: 65, maxOrderQuantity: 1000, orders: 6 },
  { supplierId: 3, productId: 4, leadTimeDays: 4, onTimeRate: 66, fillRate: 80, completionRate: 65, maxOrderQuantity: 1000, orders: 5 },
  { supplierId: 3, productId: 6, leadTimeDays: 3, onTimeRate: 64, fillRate: 79, completionRate: 65, maxOrderQuantity: 1000, orders: 4 },
  { supplierId: 4, productId: 1, leadTimeDays: 7, onTimeRate: 97, fillRate: 99, completionRate: 97, maxOrderQuantity: 1000, orders: 14 },
  { supplierId: 4, productId: 3, leadTimeDays: 7, onTimeRate: 96, fillRate: 98, completionRate: 97, maxOrderQuantity: 1000, orders: 10 },
  { supplierId: 4, productId: 5, leadTimeDays: 8, onTimeRate: 95, fillRate: 97, completionRate: 97, maxOrderQuantity: 1000, orders: 6 },
  { supplierId: 4, productId: 8, leadTimeDays: 6, onTimeRate: 94, fillRate: 98, completionRate: 97, maxOrderQuantity: 1000, orders: 7 },
];
export const purchaseOrders = [
  { id: 1, number: "PO-3001", supplierId: 1, productId: 1, quantity: 500, expected: "2026-12-22", received: 0, status: "Shipped" },
  { id: 2, number: "PO-3002", supplierId: 1, productId: 6, quantity: 300, expected: "2026-12-14", received: 120, status: "Partially received" },
  { id: 3, number: "PO-3003", supplierId: 2, productId: 2, quantity: 40, expected: "2026-12-26", received: 0, status: "Draft" },
];
export const drivers = [
  { id: 1, name: "Suresh Kumar", phone: "+91 90000 10001", licence: "KA01-2019-1111", status: "On delivery" },
  { id: 2, name: "Imran Pasha", phone: "+91 90000 10002", licence: "KA05-2017-2222", status: "Available" },
  { id: 3, name: "Lakshmi Devi", phone: "+91 90000 10003", licence: "KA03-2020-3333", status: "Off duty" },
];
export const vehicles = [
  { id: 1, reg: "KA-01-AB-1234", type: "Mini truck", capacityKg: 1000, status: "On delivery", maintenanceDue: "2027-01-15" },
  { id: 2, reg: "KA-05-CD-5678", type: "Van", capacityKg: 600, status: "Available", maintenanceDue: "2026-12-30" },
  { id: 3, reg: "KA-03-EF-9012", type: "Truck", capacityKg: 4000, status: "Under maintenance", maintenanceDue: "2026-12-10" },
];
