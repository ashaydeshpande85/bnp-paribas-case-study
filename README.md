
# Trading Reservation Service
Features:
- MySQL + Spring Boot + Swagger
- Reservation -> Pay -> Confirm workflow
- Reservation expiry scheduler (15 min configurable)
- Pessimistic locking prevents overselling
- Correlation ID filter
- Actuator metrics

Run:
1. Create MySQL DB: tradingdb
2. Update application.yml
3. mvn spring-boot:run
Swagger:
http://localhost:8080/swagger-ui.html


Product Request JSON: POST /products
Request1 :
{
"name": "NVIDIA Stock Bundle",
"totalQuantity": 100
}

Request 2:
{
"name": "JPMC Stock Bundle",
"totalQuantity": 200
}



Place Order API
POST /orders
Request:

Request 1:
{
"productId": 1,
"quantity": 5
}

Request 2:
{
"productId": 2,
"quantity": 15
}



Confirm Payment API
POST /orders/101/pay
Request:

Request 1:
{
"paymentReference": "PAY-20260610-12345"
}

No Request 2: The record should change the status to EXPIRED after 15 minutes of placing the order. 
You can check the status by GET /orders/1 or /orders/2