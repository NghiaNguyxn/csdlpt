import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const PRODUCT_ID = Number(__ENV.PRODUCT_ID || 1);
const QUANTITY = Number(__ENV.QUANTITY || 30);

const successOrders = new Counter('multi_site_order_success_total');
const businessErrors = new Counter('multi_site_order_business_error_total');
const httpErrors = new Counter('multi_site_order_http_error_total');
const insufficientStockErrors = new Counter('multi_site_order_insufficient_stock_total');
const successfulResponseRate = new Rate('multi_site_order_success_response_rate');

export const options = {
  scenarios: {
    concurrent_orders: {
      executor: 'shared-iterations',
      vus: Number(__ENV.VUS || 2),
      iterations: Number(__ENV.ITERATIONS || 2),
      maxDuration: __ENV.MAX_DURATION || '30s',
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<10000'],
    http_req_failed: ['rate<0.5'],
  },
};

const customers = [
  {
    name: 'ana-hn',
    email: __ENV.EMAIL_1 || 'ana@gmail.com',
    customerId: Number(__ENV.CUSTOMER_ID_1 || 1),
  },
  {
    name: 'hn04',
    email: __ENV.EMAIL_2 || 'hn04@example.com',
    customerId: Number(__ENV.CUSTOMER_ID_2 || 4),
  },
];

export default function () {
  const customer = customers[(__VU - 1) % customers.length];

  group(`distributed order - ${customer.name}`, () => {
    const payload = JSON.stringify({
      customerId: customer.customerId,
      items: [
        {
          productId: PRODUCT_ID,
          quantity: QUANTITY,
        },
      ],
    });

    const response = http.post(`${BASE_URL}/api/orders/distributed`, payload, {
      headers: {
        'Content-Type': 'application/json',
        'User-Email': customer.email,
      },
      tags: {
        api: 'distributed-order',
        customer: customer.name,
      },
    });

    const body = parseJson(response);
    const appCode = body && body.code;
    const appMessage = body && body.message;
    const isHttpOk = response.status >= 200 && response.status < 300;
    const isAppSuccess = isHttpOk && appCode === 1000;
    const isBusinessError = !isHttpOk && appCode !== undefined;

    successfulResponseRate.add(isAppSuccess);

    if (isAppSuccess) {
      successOrders.add(1);
    } else if (isBusinessError) {
      businessErrors.add(1);
      if (appCode === 2001) {
        insufficientStockErrors.add(1);
      }
    } else {
      httpErrors.add(1);
    }

    check(response, {
      'response is json': () => body !== null,
      'response has application code': () => appCode !== undefined,
      'success or expected business error': () => isAppSuccess || isBusinessError,
      'no unknown server error': () => appCode !== 9999,
    });

    if (!isAppSuccess) {
      console.log(JSON.stringify({
        vu: __VU,
        iter: __ITER,
        customer: customer.name,
        httpStatus: response.status,
        code: appCode,
        message: appMessage || response.body,
      }));
    }
  });

  sleep(Number(__ENV.SLEEP || 0));
}

function parseJson(response) {
  try {
    return response.json();
  } catch (e) {
    return null;
  }
}
