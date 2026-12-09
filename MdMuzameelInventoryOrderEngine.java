import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MdMuzameelInventoryOrderEngine {

    enum OrderStatus {
        CREATED, RESERVED, CONFIRMED, CANCELLED
    }

    static class Product {
        final String sku;
        final String name;
        final double unitPrice;
        int availableStock;
        int reservedStock;

        Product(String sku, String name, double unitPrice, int availableStock) {
            this.sku = sku;
            this.name = name;
            this.unitPrice = unitPrice;
            this.availableStock = availableStock;
            this.reservedStock = 0;
        }

        int totalStock() {
            return availableStock + reservedStock;
        }

        @Override
        public String toString() {
            return sku + " (" + name + ") - Price: $" + String.format("%.2f", unitPrice)
                    + ", Avail: " + availableStock + ", Reserved: " + reservedStock;
        }
    }

    static class OrderLine {
        final String sku;
        final int quantity;
        final double unitPriceAtOrder;

        OrderLine(String sku, int quantity, double unitPriceAtOrder) {
            this.sku = sku;
            this.quantity = quantity;
            this.unitPriceAtOrder = unitPriceAtOrder;
        }

        double lineTotal() {
            return quantity * unitPriceAtOrder;
        }

        @Override
        public String toString() {
            return sku + " x" + quantity + " @ $" + String.format("%.2f", unitPriceAtOrder)
                    + " = $" + String.format("%.2f", lineTotal());
        }
    }

    static class Order {
        final String orderId;
        final String customerName;
        final String createdBy;
        final LocalDateTime createdAt;
        final List<OrderLine> lines = new ArrayList<>();
        OrderStatus status;
        double discountPercent;

        Order(String orderId, String customerName, String createdBy, LocalDateTime createdAt) {
            this.orderId = orderId;
            this.customerName = customerName;
            this.createdBy = createdBy;
            this.createdAt = createdAt;
            this.status = OrderStatus.CREATED;
            this.discountPercent = 0.0;
        }

        void addLine(OrderLine line) {
            lines.add(line);
        }

        double subtotal() {
            double sum = 0.0;
            for (OrderLine line : lines) {
                sum += line.lineTotal();
            }
            return sum;
        }

        double discountAmount() {
            return subtotal() * (discountPercent / 100.0);
        }

        double netTotal() {
            return subtotal() - discountAmount();
        }

        @Override
        public String toString() {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            return orderId + " | Customer: " + customerName + " | Status: " + status
                    + " | Total: $" + String.format("%.2f", netTotal())
                    + " | By: " + createdBy + " (" + createdAt.format(fmt) + ")";
        }
    }

    private final String operatorName;
    private final Map<String, Product> catalog = new LinkedHashMap<>();
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final Deque<String> auditEvents = new ArrayDeque<>();
    private int orderSequence = 1001;

    public MdMuzameelInventoryOrderEngine(String operatorName) {
        this.operatorName = operatorName;
        recordAudit("Initialized engine for operator: " + operatorName);
    }

    private void recordAudit(String message) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        auditEvents.addLast("[" + timestamp + "] " + message);
    }

    public void addProduct(String sku, String name, double unitPrice, int initialStock) {
        if (sku == null || sku.isBlank() || unitPrice < 0 || initialStock < 0) {
            throw new IllegalArgumentException("Invalid product details");
        }
        Product existing = catalog.get(sku);
        if (existing == null) {
            catalog.put(sku, new Product(sku, name, unitPrice, initialStock));
            recordAudit("Added product " + sku + " with stock " + initialStock);
        } else {
            existing.availableStock += initialStock;
            recordAudit("Restocked product " + sku + " by +" + initialStock);
        }
    }

    public Optional<Product> findProduct(String sku) {
        return Optional.ofNullable(catalog.get(sku));
    }

    public Order createOrder(String customerName, Map<String, Integer> requestedItems) {
        if (customerName == null || customerName.isBlank()) {
            throw new IllegalArgumentException("Customer name is required");
        }
        if (requestedItems == null || requestedItems.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }

        for (Map.Entry<String, Integer> entry : requestedItems.entrySet()) {
            String sku = entry.getKey();
            int qty = entry.getValue();
            Product product = catalog.get(sku);
            if (product == null || qty <= 0 || product.availableStock < qty) {
                recordAudit("Failed order attempt for " + customerName + " on SKU " + sku);
                throw new IllegalStateException("Insufficient stock or invalid SKU: " + sku);
            }
        }

        String orderId = "ORD-" + (orderSequence++);
        Order order = new Order(orderId, customerName.trim(), operatorName, LocalDateTime.now());

        for (Map.Entry<String, Integer> entry : requestedItems.entrySet()) {
            String sku = entry.getKey();
            int qty = entry.getValue();
            Product product = catalog.get(sku);
            product.availableStock -= qty;
            product.reservedStock += qty;
            order.addLine(new OrderLine(sku, qty, product.unitPrice));
        }

        order.status = OrderStatus.RESERVED;
        orders.put(orderId, order);
        recordAudit("Created & reserved " + orderId + " for " + customerName);
        return order;
    }

    public void applyVolumeDiscount(String orderId) {
        Order order = getOrderOrThrow(orderId);
        if (order.status == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Cannot discount a cancelled order");
        }
        double sub = order.subtotal();
        if (sub >= 500.0) {
            order.discountPercent = 15.0;
        } else if (sub >= 250.0) {
            order.discountPercent = 10.0;
        } else if (sub >= 100.0) {
            order.discountPercent = 5.0;
        } else {
            order.discountPercent = 0.0;
        }
        recordAudit("Applied " + order.discountPercent + "% discount to " + orderId);
    }

    public void confirmOrder(String orderId) {
        Order order = getOrderOrThrow(orderId);
        if (order.status != OrderStatus.RESERVED) {
            throw new IllegalStateException("Only RESERVED orders can be confirmed");
        }
        for (OrderLine line : order.lines) {
            Product product = catalog.get(line.sku);
            if (product != null) {
                product.reservedStock -= line.quantity;
            }
        }
        order.status = OrderStatus.CONFIRMED;
        recordAudit("Confirmed " + orderId + " (net: $" + String.format("%.2f", order.netTotal()) + ")");
    }

    public void cancelOrder(String orderId) {
        Order order = getOrderOrThrow(orderId);
        if (order.status == OrderStatus.CANCELLED) {
            return;
        }
        for (OrderLine line : order.lines) {
            Product product = catalog.get(line.sku);
            if (product != null) {
                if (order.status == OrderStatus.RESERVED) {
                    product.reservedStock -= line.quantity;
                    product.availableStock += line.quantity;
                } else if (order.status == OrderStatus.CONFIRMED) {
                    product.availableStock += line.quantity;
                }
            }
        }
        order.status = OrderStatus.CANCELLED;
        recordAudit("Cancelled " + orderId + " and restored inventory");
    }

    private Order getOrderOrThrow(String orderId) {
        Order order = orders.get(orderId);
        if (order == null) {
            throw new NoSuchElementException("Order not found: " + orderId);
        }
        return order;
    }

    public List<Product> getLowStockProducts(int threshold) {
        List<Product> lowStock = new ArrayList<>();
        for (Product p : catalog.values()) {
            if (p.availableStock <= threshold) {
                lowStock.add(p);
            }
        }
        lowStock.sort(Comparator.comparingInt(p -> p.availableStock));
        return lowStock;
    }

    public double totalConfirmedRevenue() {
        double total = 0.0;
        for (Order order : orders.values()) {
            if (order.status == OrderStatus.CONFIRMED) {
                total += order.netTotal();
            }
        }
        return total;
    }

    public void printSummaryReport() {
        System.out.println("====================================================");
        System.out.println("INVENTORY & ORDER SUMMARY - MAINTAINED BY: " + operatorName);
        System.out.println("====================================================");
        System.out.println("-- Catalog --");
        for (Product p : catalog.values()) {
            System.out.println("  " + p);
        }
        System.out.println("-- Orders --");
        for (Order o : orders.values()) {
            System.out.println("  " + o);
            for (OrderLine line : o.lines) {
                System.out.println("      * " + line);
            }
        }
        System.out.println("-- Confirmed Revenue: $" + String.format("%.2f", totalConfirmedRevenue()) + " --");
        System.out.println("-- Audit Trail --");
        for (String event : auditEvents) {
            System.out.println("  " + event);
        }
        System.out.println("====================================================");
    }

    public static void main(String[] args) {
        MdMuzameelInventoryOrderEngine engine = new MdMuzameelInventoryOrderEngine("Md Muzameel");

        engine.addProduct("SKU-101", "Mechanical Keyboard", 85.00, 25);
        engine.addProduct("SKU-102", "Wireless Mouse", 45.00, 40);
        engine.addProduct("SKU-103", "USB-C Hub", 60.00, 15);
        engine.addProduct("SKU-104", "27-inch Monitor", 290.00, 10);

        Map<String, Integer> firstCart = new LinkedHashMap<>();
        firstCart.put("SKU-101", 2);
        firstCart.put("SKU-103", 2);
        Order firstOrder = engine.createOrder("Rohan Verma", firstCart);
        engine.applyVolumeDiscount(firstOrder.orderId);
        engine.confirmOrder(firstOrder.orderId);

        Map<String, Integer> secondCart = new LinkedHashMap<>();
        secondCart.put("SKU-104", 2);
        Order secondOrder = engine.createOrder("Ananya Rao", secondCart);
        engine.applyVolumeDiscount(secondOrder.orderId);

        Map<String, Integer> thirdCart = new LinkedHashMap<>();
        thirdCart.put("SKU-102", 3);
        Order thirdOrder = engine.createOrder("Karthik Nair", thirdCart);
        engine.applyVolumeDiscount(thirdOrder.orderId);
        engine.confirmOrder(thirdOrder.orderId);

        engine.cancelOrder(secondOrder.orderId);

        engine.printSummaryReport();

        System.out.println("Low stock (<= 15): " + engine.getLowStockProducts(15));
    }
}
