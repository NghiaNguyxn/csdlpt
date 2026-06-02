# Hệ thống bán hàng trực tuyến đa kho

Đây là đồ án Cơ sở dữ liệu phân tán cho bài toán bán hàng online nhiều kho. Hệ thống mô phỏng 3 site cơ sở dữ liệu theo khu vực:

- `HN`: Hà Nội
- `DN`: Đà Nẵng
- `HCM`: TP.HCM

Ngoài 3 site phân tán, project có thêm một database `CENTRAL` dùng cho benchmark so sánh truy vấn tập trung và truy vấn phân tán.

## Chức năng chính

- Quản lý sản phẩm, danh mục, kho hàng.
- Quản lý khách hàng theo site chính.
- Tra cứu tồn kho theo site và toàn hệ thống.
- Nhập/trừ tồn kho theo kho. Site ghi tồn kho được suy ra từ `warehouse.site_id`.
- Đặt hàng liên site, hỗ trợ nhiều sản phẩm trong một đơn.
- Mô phỏng 2PC học thuật ở tầng ứng dụng bằng `transaction_log`, `transaction_participant_log` và `reserved_quantity`.
- Mô phỏng các truy vấn phân tán và báo cáo doanh thu/top sản phẩm.
- Benchmark so sánh tồn kho tập trung và tồn kho phân tán.

## Mô hình phân tán

- `inventory`: phân mảnh ngang theo site.
- `orders`, `order_detail`: lưu tại site điều phối của khách hàng.
- `customer_profile`: phân mảnh theo site chính của khách hàng.
- `customer_identity`: nhân bản giữa các site để xác định site chính.
- `category`, `warehouse`, `product_basic`: dữ liệu dùng chung, được nhân bản.
- `product_detail`: phần chi tiết sản phẩm, đóng vai trò mảnh dọc/master tại HN.

## Công nghệ

- Java 21
- Spring Boot
- Spring Data JPA
- PostgreSQL
- Docker Compose
- Lombok
- MapStruct
- Maven

## Yêu cầu môi trường

Cần cài:

- JDK 21
- Docker Desktop hoặc Docker Engine
- Maven, hoặc dùng Maven wrapper `mvnw.cmd`/`./mvnw`

Kiểm tra nhanh:

```bash
java -version
docker --version
mvn -version
```

## Cấu hình database

Project dùng 4 PostgreSQL container:

| Database | Container | Port local | Database | User | Password |
| --- | --- | --- | --- | --- | --- |
| HN | `site_hn_db` | `5431` | `sales_db` | `admin` | `123456` |
| DN | `site_dn_db` | `5434` | `sales_db` | `admin` | `123456` |
| HCM | `site_hcm_db` | `5433` | `sales_db` | `admin` | `123456` |
| CENTRAL | `central_sales_db` | `5435` | `sales_db` | `admin` | `123456` |

Schema và seed data nằm trong:

```text
init-db/site_hn/01_init.sql
init-db/site_dn/01_init.sql
init-db/site_hcm/01_init.sql
init-db/site_central/01_init.sql
```

## Cách chạy

### 1. Clone project

```bash
git clone <repository-url>
cd csdlpt
```

### 2. Khởi động database

```bash
docker compose up -d
```

Kiểm tra container:

```bash
docker ps
```

### 3. Chạy Spring Boot

Trên Windows:

```bash
mvnw.cmd spring-boot:run
```

Hoặc nếu đã cài Maven:

```bash
mvn spring-boot:run
```

Server chạy tại:

```text
http://localhost:8080
```

### 4. Compile kiểm tra

```bash
mvn -q -DskipTests compile
```

Một số API riêng tư cần header:

```http
User-Email: bt@gmail.com
```

Header này được dùng để xác định site chính của khách hàng và set `SiteContextHolder`.

## API demo nhanh

### Tra cứu tồn kho theo site

```http
GET /api/inventories/1/local?siteCode=HCM
```

### Tra cứu tồn kho toàn hệ thống

```http
GET /api/inventories/1/global
```

### Nhập tồn kho

Không cần truyền `targetSite`. Hệ thống tự suy ra site sở hữu kho từ `warehouseId`.

```http
POST /api/inventories/add
Content-Type: application/json
User-Email: bt@gmail.com
```

```json
{
  "productId": 1,
  "warehouseId": 1,
  "quantity": 50
}
```

### Đặt hàng liên site

```http
POST /api/orders/distributed
Content-Type: application/json
User-Email: bt@gmail.com
```

```json
{
  "customerId": 2,
  "items": [
    {
      "productId": 1,
      "quantity": 60
    },
    {
      "productId": 2,
      "quantity": 20
    }
  ]
}
```

### Demo ABORT của 2PC

```json
{
  "customerId": 2,
  "simulateVoteNoSite": "HN",
  "items": [
    {
      "productId": 1,
      "quantity": 60
    }
  ]
}
```

### Lọc đơn hàng theo trạng thái

```http
GET /api/orders?status=PENDING
GET /api/orders/site/DN?status=COMPLETED
```

Có thể lọc thêm theo khách hàng bằng `customerId`:

```http
GET /api/orders?customerId=2
GET /api/orders?customerId=2&status=PENDING
GET /api/orders/site/DN?customerId=2&status=COMPLETED
```

### Benchmark tập trung và phân tán

```http
GET /api/benchmarks/global-stock?productId=1&iterations=100&warmup=10
```

## Test đồng thời bằng k6

Script k6 cho đặt hàng liên site đồng thời nằm ở:

```text
load-tests/k6/multi-site-order.js
```

Chạy mặc định 2 virtual users, 2 request:

```bash
k6 run load-tests/k6/multi-site-order.js
```

Tùy chỉnh số lượng request và sản phẩm:

```bash
k6 run ^
  -e BASE_URL=http://localhost:8080 ^
  -e VUS=2 ^
  -e ITERATIONS=2 ^
  -e PRODUCT_ID=1 ^
  -e QUANTITY=40 ^
  load-tests/k6/multi-site-order.js
```

Nếu backend trả lỗi nghiệp vụ như không đủ tồn kho, script sẽ in JSON gồm `httpStatus`, `code`, `message` để dễ quan sát kết quả concurrency.

## Giao thức 2PC mô phỏng

Project không dùng XA/JTA production 2PC. Đây là mô phỏng học thuật ở tầng ứng dụng.

Luồng chính:

1. Coordinator xác định các participant cần xuất hàng.
2. Coordinator ghi `transaction_log = PREPARED`.
3. Participant thực hiện PREPARE:
   - khóa dòng inventory bằng pessimistic lock;
   - chuyển `quantity` sang `reserved_quantity`;
   - ghi `transaction_participant_log = PREPARED`.
4. Nếu tất cả participant Vote YES:
   - coordinator ghi global `COMMITTED`;
   - participant giảm `reserved_quantity`;
   - đơn hàng được lưu với trạng thái `PENDING`.
5. Nếu có Vote NO hoặc lỗi trước global commit:
   - coordinator ghi global `ABORTED`;
   - participant đã PREPARED trả `reserved_quantity` về `quantity`.

`reserved_quantity` được dùng để biểu diễn trạng thái prepared bền vững, thay cho việc giữ database lock xuyên suốt nhiều pha như 2PC chuẩn trong DBMS.

## Xử lý đồng thời

- Các thao tác ghi tồn kho dùng transaction manager theo đúng site.
- Repository inventory dùng pessimistic write lock, tương đương `SELECT ... FOR UPDATE`.
- Khi đặt hàng đồng thời, hệ thống khóa dòng tồn kho trước khi chuyển sang trạng thái reserved.
- Nếu tồn kho thay đổi giữa bước allocation và prepare, hệ thống có thể phân bổ lại hoặc trả lỗi tồn kho đã thay đổi.
- Hệ thống đảm bảo không ghi `quantity` âm.

## Khi một site bị down

- Global stock vẫn trả kết quả, site down được tạm tính là `0`.
- Local stock theo site down trả lỗi ngữ nghĩa `SITE_CONNECTION_ERROR`.
- Order liên site bỏ qua site down nếu site đó chưa trở thành participant và các site còn lại vẫn đủ hàng.
- Nếu site đã thành participant trong 2PC mà bị lỗi, giao dịch cần abort hoặc recovery theo log.
- Timeout datasource được cấu hình khoảng 5 giây để tránh chờ mặc định 30 giây khi DB không hoạt động.

## Reset database

Nếu muốn chạy lại toàn bộ seed data từ đầu:

```bash
docker compose down -v
docker compose up -d
```

Lưu ý: `down -v` sẽ xóa volume database hiện tại.

## Một số lỗi thường gặp

### Không thấy bảng mới sau khi sửa SQL init

PostgreSQL Docker chỉ chạy script trong `init-db` khi database được tạo lần đầu. Nếu container/volume đã tồn tại, script không tự chạy lại.

Cách reset:

```bash
docker compose down -v
docker compose up -d
```

### API trả lỗi sau khoảng 5 giây khi một site down

Đây là hành vi mong muốn. Datasource timeout được cấu hình để phát hiện site không hoạt động nhanh hơn mặc định 30 giây.

### Log tiếng Việt bị lỗi dấu

Đảm bảo IDE/terminal đang dùng UTF-8. Trên Windows PowerShell có thể chạy:

```powershell
chcp 65001
```

## Tài liệu đồ án

Các tài liệu phân tích và đề bài nằm trong:

```text
Báo cáo/
```
