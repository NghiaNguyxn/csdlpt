# Hệ thống bán hàng trực tuyến đa kho

Đây là đồ án Cơ sở dữ liệu phân tán cho bài toán bán hàng online nhiều kho. Hệ thống mô phỏng 3 site cơ sở dữ liệu theo khu vực:

- `HN`: Hà Nội
- `DN`: Đà Nẵng
- `HCM`: TP.HCM

Ngoài 3 site phân tán, project có thêm database `CENTRAL` dùng cho benchmark so sánh truy vấn tập trung và truy vấn phân tán.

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
- Postman nếu muốn test bằng collection trong thư mục `postman/`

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

## Test bằng Postman

Các API demo nằm trong thư mục:

```text
postman/
```

Cách dùng:

1. Mở Postman.
2. Import collection/folder trong `postman/collections/csdlpt`.
3. Tạo hoặc chọn environment có biến:

```text
baseUrl=http://localhost:8080/api
productId=1
```

4. Với các API cần xác định site người dùng, thêm header:

```http
User-Email: bt@gmail.com
```

Một số email seed thường dùng để demo:

```text
ana@gmail.com
hn04@example.com
bt@gmail.com
```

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

## Test đồng thời bằng PowerShell

Có thể mô phỏng 2 request đặt hàng liên site chạy cùng lúc bằng `Start-Job` trong PowerShell.
Ví dụ dưới đây gửi 2 đơn hàng đồng thời cho `productId = 1`, mỗi đơn đặt `quantity = 40`.
Kết quả được in ra JSON, bao gồm cả response thành công và lỗi nghiệp vụ do backend trả về.

```powershell
$req1 = {
  function Invoke-OrderRequest {
    param (
      [string] $Name,
      [string] $Email,
      [long] $CustomerId
    )

    try {
      $response = Invoke-RestMethod `
        -Uri "http://localhost:8080/api/orders/distributed" `
        -Method Post `
        -Headers @{ "User-Email" = $Email } `
        -ContentType "application/json" `
        -Body "{
          `"customerId`": $CustomerId,
          `"items`": [
            { `"productId`": 1, `"quantity`": 40 }
          ]
        }"

      [PSCustomObject]@{
        request = $Name
        httpError = $false
        response = $response
      }
    } catch {
      $body = $null

      if ($_.Exception.Response -ne $null) {
        $stream = $_.Exception.Response.GetResponseStream()
        $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
        $body = $reader.ReadToEnd()
        $reader.Close()
      }

      if ([string]::IsNullOrWhiteSpace($body)) {
        $body = $_.Exception.Message
      }

      try {
        $parsed = $body | ConvertFrom-Json
      } catch {
        $parsed = $body
      }

      [PSCustomObject]@{
        request = $Name
        httpError = $true
        response = $parsed
      }
    }
  }

  Invoke-OrderRequest `
    -Name "request-1-ana" `
    -Email "ana@gmail.com" `
    -CustomerId 1
}

$req2 = {
  function Invoke-OrderRequest {
    param (
      [string] $Name,
      [string] $Email,
      [long] $CustomerId
    )

    try {
      $response = Invoke-RestMethod `
        -Uri "http://localhost:8080/api/orders/distributed" `
        -Method Post `
        -Headers @{ "User-Email" = $Email } `
        -ContentType "application/json" `
        -Body "{
          `"customerId`": $CustomerId,
          `"items`": [
            { `"productId`": 1, `"quantity`": 40 }
          ]
        }"

      [PSCustomObject]@{
        request = $Name
        httpError = $false
        response = $response
      }
    } catch {
      $body = $null

      if ($_.Exception.Response -ne $null) {
        $stream = $_.Exception.Response.GetResponseStream()
        $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
        $body = $reader.ReadToEnd()
        $reader.Close()
      }

      if ([string]::IsNullOrWhiteSpace($body)) {
        $body = $_.Exception.Message
      }

      try {
        $parsed = $body | ConvertFrom-Json
      } catch {
        $parsed = $body
      }

      [PSCustomObject]@{
        request = $Name
        httpError = $true
        response = $parsed
      }
    }
  }

  Invoke-OrderRequest `
    -Name "request-2-hn04" `
    -Email "hn04@example.com" `
    -CustomerId 4
}

$j1 = Start-Job $req1
$j2 = Start-Job $req2

Wait-Job $j1, $j2 | Out-Null

$results = Receive-Job $j1, $j2

Remove-Job $j1, $j2

$results | ConvertTo-Json -Depth 20
```

Nên reset tồn kho của sản phẩm demo trước khi chạy lại nhiều lần, để kết quả dễ quan sát. Sau khi chạy, kiểm tra `inventory`, `transaction_log` và `transaction_participant_log` để chứng minh hệ thống không ghi tồn kho âm và các participant đã đi qua trạng thái `PREPARED`/`COMMITTED` hoặc `ABORTED`.

## Giao thức 2PC mô phỏng

Project không dùng XA/JTA production 2PC. Đây là mô phỏng học thuật ở tầng ứng dụng.

Luồng chính:

1. Coordinator tạo `transactionId` và ghi nhận giao dịch bắt đầu pha prepare trong `transaction_log`.
2. Coordinator duyệt các site/kho theo thứ tự ưu tiên, site local trước.
3. Với từng warehouse, coordinator gọi PREPARE tới participant.
4. Participant thực hiện PREPARE bằng native SQL atomic:
   - khóa đúng dòng `inventory` bằng `FOR UPDATE`;
   - tính số lượng có thể giữ bằng `LEAST(quantity, remainingQuantity)`;
   - chuyển hàng từ `quantity` sang `reserved_quantity`;
   - ghi `transaction_participant_log = PREPARED`;
   - trả về số lượng thực sự giữ được.
5. Coordinator chỉ tạo allocation sau khi participant reserve hàng thành công.
6. Nếu reserve đủ hàng toàn đơn:
   - hệ thống tạo `orders` và `order_detail` tại site điều phối;
   - coordinator ghi global `COMMITTED`;
   - coordinator gọi COMMIT tới các participant đã `PREPARED`;
   - participant giảm `reserved_quantity`;
   - participant log chuyển từ `PREPARED` sang `COMMITTED`.
7. Nếu không reserve đủ hàng, có Vote NO hoặc lỗi trước global commit:
   - coordinator ghi global `ABORTED`;
   - các participant đã `PREPARED` trả `reserved_quantity` về `quantity`;
   - participant log chuyển từ `PREPARED` sang `ABORTED`.

`reserved_quantity` được dùng để biểu diễn trạng thái prepared bền vững, thay cho việc giữ database lock xuyên suốt nhiều pha như 2PC chuẩn trong DBMS.

## Xử lý đồng thời

- Các thao tác ghi tồn kho dùng transaction manager theo đúng site.
- PREPARE của đặt hàng liên site dùng native SQL atomic trên PostgreSQL.
- Allocation chỉ được tạo sau khi participant đã reserve hàng thành công.
- Nếu một request khác đã lấy hết hàng ở một warehouse, request sau sẽ reserve được `0` và tự thử warehouse/site tiếp theo.
- Hệ thống đảm bảo không ghi `quantity` âm.
- Sau global `COMMITTED`, nếu participant commit lỗi tạm thời, coordinator retry COMMIT participant thay vì ABORT.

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
