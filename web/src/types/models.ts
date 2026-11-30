export interface ApiResponse<T> {
  code: number;
  data: T;
  message: string;
}

export interface PageResult<T> {
  records: T[];
  total: number;
  size: number;
  current: number;
  pages: number;
}

export interface PageQuery {
  current?: number;
  pageSize?: number;
  searchText?: string;
  sortField?: string;
  sortOrder?: string;
}

export interface UserVO {
  id: number;
  userName?: string;
  userAccount?: string;
  userPhone?: string;
  avatar?: string;
  userProfile?: string;
  userRole?: 'user' | 'manager' | 'admin' | string;
  status?: number;
  createTime?: string;
  updateTime?: string;
}

export interface CategoryVO {
  id: number;
  name?: string;
  sort?: number;
  createTime?: string;
  updateTime?: string;
}

export interface ShopMediaVO {
  id: number;
  shopId: number;
  type?: number;
  url?: string;
  sortNo?: number;
  isCover?: number;
  fileName?: string;
  contentType?: string;
  fileSize?: number;
  createTime?: string;
}

export interface ShopVO {
  id: number;
  managerId?: number;
  userVO?: UserVO;
  isFavorite?: boolean;
  name?: string;
  description?: string;
  tags?: string[];
  categoryId?: number;
  longitude?: number | string;
  latitude?: number | string;
  address?: string;
  city?: string;
  businessStatus?: number;
  auditStatus?: number;
  avgScore?: number | string;
  ratingCount?: number;
  commentCount?: number;
  favoriteCount?: number;
  coverImage?: string;
  mediaList?: ShopMediaVO[];
  viewCount?: number;
  createTime?: string;
  updateTime?: string;
}

export interface CouponVO {
  id: number;
  shopId: number;
  title?: string;
  description?: string;
  type?: number;
  price?: number | string;
  discountPrice?: number | string;
  stock?: number;
  availableStartTime?: string;
  availableEndTime?: string;
  useStartTime?: string;
  useEndTime?: string;
  status?: number;
  createTime?: string;
  updateTime?: string;
}

export interface CommentVO {
  id: number;
  userId: number;
  userVO?: UserVO;
  shopId: number;
  shopVO?: ShopVO;
  content?: string;
  likeCount?: number;
  status?: number;
  createTime?: string;
  updateTime?: string;
}

export interface FavoriteVO {
  id: number;
  userId: number;
  userVO?: UserVO;
  shopId: number;
  shopVO?: ShopVO;
  createTime?: string;
  updateTime?: string;
}

export interface ShopRatingVO {
  id: number;
  userId: number;
  userVO?: UserVO;
  shopId: number;
  shopVO?: ShopVO;
  score?: number;
  createTime?: string;
  updateTime?: string;
}

export interface CouponOrderVO {
  id: number;
  orderNo?: string;
  userId: number;
  userVO?: UserVO;
  shopId: number;
  shopVO?: ShopVO;
  couponId: number;
  couponVO?: CouponVO;
  userCouponId?: number;
  totalAmount?: number | string;
  payAmount?: number | string;
  status?: number;
  payTime?: string;
  payType?: string;
  cancelTime?: string;
  finishTime?: string;
  createTime?: string;
  updateTime?: string;
}

export interface UserCouponVO {
  id: number;
  userId: number;
  userVO?: UserVO;
  couponId: number;
  couponVO?: CouponVO;
  orderId?: number;
  orderNo?: string;
  shopVO?: ShopVO;
  code?: string;
  status?: number;
  obtainTime?: string;
  useTime?: string;
  expireTime?: string;
  createTime?: string;
  updateTime?: string;
}

export type MonitorHealthState = 'HEALTHY' | 'DEGRADED' | 'UNHEALTHY' | 'UNKNOWN';

export interface MonitorHttpSummary {
  requests: number;
  failures: number;
  failureRate: number;
  averageDurationMs: number;
  p95DurationMs: number;
}

export interface MonitorComponentHealth {
  component: 'REDIS' | 'MYSQL' | 'RABBITMQ';
  state: MonitorHealthState;
  calls: number;
  failures: number;
  failureRate: number;
  averageDurationMs: number;
  p95DurationMs: number;
  lastSeenAt?: string;
}

export interface MonitorTrendPoint {
  time: string;
  requests: number;
  failures: number;
  averageDurationMs: number;
}

export interface MonitorOverview {
  available: boolean;
  message: string;
  clusterStatus: string;
  windowMinutes: number;
  generatedAt: string;
  http: MonitorHttpSummary;
  components: MonitorComponentHealth[];
  trend: MonitorTrendPoint[];
}

export interface TraceSummary {
  timestamp: string;
  traceId: string;
  route: string;
  httpMethod: string;
  httpStatus: number;
  status: 'SUCCESS' | 'FAILED';
  durationMs: number;
  sampleWeight?: number;
}

export interface TracePage {
  total: number;
  records: TraceSummary[];
}

export interface TraceEvent {
  timestamp: string;
  serviceName?: string;
  environment?: string;
  eventType: string;
  traceId: string;
  spanId: string;
  parentSpanId?: string;
  component: string;
  operation: string;
  status: 'SUCCESS' | 'FAILED';
  durationMs: number;
  httpMethod?: string;
  route?: string;
  httpStatus?: number;
  messageId?: string;
  destination?: string;
  queueWaitMs?: number;
  errorType?: string;
  errorMessage?: string;
}

export interface LoginRequest {
  userAccount: string;
  userPassword: string;
}

export interface PhoneLoginRequest {
  userPhone: string;
  code: string;
}

export interface RegisterRequest {
  userAccount: string;
  userPassword: string;
}
