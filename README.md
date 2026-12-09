# md-muzameel-inventory-order-engine
Java inventory reservation
# MdMuzameelInventoryOrderEngine

A standalone Java program that manages product inventory, order reservations, tiered volume discounts, order confirmation and cancellation lifecycles, low-stock alerts, and timestamped audit logging.

## Key Features
- **Inventory Stock Reservation:** Moves stock from available to reserved when an order is created, validates SKU availability, and restores inventory on cancellation.
- **Tiered Volume Discounts:** Calculates order subtotals and applies percentage discounts (`5%`, `10%`, or `15%`) based on order value tiers.
- **Order Confirmation & Cancellation:** Transitions orders across `CREATED`, `RESERVED`, `CONFIRMED`, and `CANCELLED` states while tracking confirmed revenue.
- **Audit Logging & Reporting:** Records timestamped actions in an audit trail and prints catalog status, order line items, and low-stock products.

## Sample Output

```text
====================================================
INVENTORY & ORDER SUMMARY - MAINTAINED BY: Md Muzameel
====================================================
-- Catalog --
  SKU-101 (Mechanical Keyboard) - Price: $85.00, Avail: 21, Reserved: 0
  SKU-102 (Wireless Mouse) - Price: $45.00, Avail: 37, Reserved: 0
  SKU-103 (USB-C Hub) - Price: $60.00, Avail: 13, Reserved: 0
  SKU-104 (27-inch Monitor) - Price: $290.00, Avail: 10, Reserved: 0
-- Orders --
  ORD-1001 | Customer: Rohan Verma | Status: CONFIRMED | Total: $275.50 | By: Md Muzameel (...)
      * SKU-101 x2 @ $85.00 = $170.00
      * SKU-103 x2 @ $60.00 = $120.00
  ORD-1002 | Customer: Ananya Rao | Status: CANCELLED | Total: $522.00 | By: Md Muzameel (...)
      * SKU-104 x2 @ $290.00 = $580.00
  ORD-1003 | Customer: Karthik Nair | Status: CONFIRMED | Total: $135.00 | By: Md Muzameel (...)
      * SKU-102 x3 @ $45.00 = $135.00
-- Confirmed Revenue: $410.50 --
-- Audit Trail --
  [...]
====================================================
Low stock (<= 15): [SKU-103 (USB-C Hub) - Price: $60.00, Avail: 13, Reserved: 0, SKU-104 (27-inch Monitor) - Price: $290.00, Avail: 10, Reserved: 0]
