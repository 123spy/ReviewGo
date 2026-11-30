import type {
  CategoryVO,
  CommentVO,
  CouponOrderVO,
  CouponVO,
  FavoriteVO,
  LoginRequest,
  PageQuery,
  PageResult,
  PhoneLoginRequest,
  RegisterRequest,
  ShopMediaVO,
  ShopRatingVO,
  ShopVO,
  UserCouponVO,
  UserVO,
  MonitorOverview,
  TraceEvent,
  TracePage,
} from '@/types/models';
import { get, post, upload } from './http';

export const authApi = {
  getCurrentUser: () => get<UserVO>('/user/get/login', undefined, { silent: true }),
  login: (payload: LoginRequest) => post<UserVO>('/user/login', payload),
  loginByPhone: (payload: PhoneLoginRequest) => post<UserVO>('/user/login/phone', payload),
  register: (payload: RegisterRequest) => post<number>('/user/register', payload),
  sendSmsCode: (phone: string) => post<boolean>('/sms/send', { phone }),
  logout: () => post<number>('/user/logout'),
  updateProfile: (payload: Partial<UserVO>) => post<boolean>('/user/edit', payload),
  uploadAvatar: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return upload<string>('/file/avatar/upload', formData);
  },
};

export const commonApi = {
  getCategories: () => get<CategoryVO[]>('/category/get/all'),
};

export const shopApi = {
  getHotShops: () => get<ShopVO[]>('/shop/hot/rating'),
  getNearShops: (payload: { longitude: number; latitude: number; distance: number; categoryId?: number }) =>
    post<ShopVO[]>('/shop/near', payload),
  listShops: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<ShopVO>>('/shop/list/page/vo', payload),
  getShopDetail: (id: number) => get<ShopVO>('/shop/get/vo', { id }),
  listShopMedia: (shopId: number) => get<ShopMediaVO[]>('/file/shop/media/list', { shopId }),
  listCoupons: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CouponVO>>('/coupon/list/page/vo', payload),
  listComments: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CommentVO>>('/comment/list/page/vo', payload),
  submitComment: (payload: { shopId: number; content: string }) => post<number>('/comment/submit', payload),
  revokeComment: (id: number) => post<boolean>('/comment/revoke', { id }),
  listRatings: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<ShopRatingVO>>('/shopRating/list/page/vo', payload),
  submitRating: (payload: { shopId: number; score: number }) => post<number>('/shopRating/submit', payload),
  revokeRating: (id: number) => post<boolean>('/shopRating/revoke', { id }),
  listFavorites: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<FavoriteVO>>('/favorite/list/page/vo', payload),
  submitFavorite: (payload: { shopId: number }) => post<number>('/favorite/submit', payload),
  revokeFavorite: (id: number) => post<boolean>('/favorite/revoke', { id }),
};

export const orderApi = {
  listOrders: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CouponOrderVO>>('/couponOrder/list/page/vo', payload),
  submitOrder: (payload: { shopId: number; couponId: number }) => post<number>('/couponOrder/submit', payload),
  payOrder: (payload: { id: number; type: string }) => post<boolean>('/couponOrder/pay', payload),
  cancelOrder: (payload: { id: number; userCouponId?: number }) => post<boolean>('/couponOrder/cancel', payload),
  listUserCoupons: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<UserCouponVO>>('/userCoupon/list/page/vo', payload),
};

export const adminApi = {
  listUsers: (payload: PageQuery & Record<string, unknown>) => post<PageResult<UserVO>>('/user/list/page/vo', payload),
  addUser: (payload: Record<string, unknown>) => post<number>('/user/add', payload),
  updateUser: (payload: Record<string, unknown>) => post<boolean>('/user/update', payload),
  deleteUser: (id: number) => post<boolean>('/user/delete', { id }),

  listShops: (payload: PageQuery & Record<string, unknown>) => post<PageResult<ShopVO>>('/shop/list/page/vo', payload),
  addShop: (payload: Record<string, unknown>) => post<number>('/shop/add', payload),
  updateShop: (payload: Record<string, unknown>) => post<boolean>('/shop/update', payload),
  deleteShop: (id: number) => post<boolean>('/shop/delete', { id }),

  listCategories: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CategoryVO>>('/category/list/page/vo', payload),
  addCategory: (payload: Record<string, unknown>) => post<number>('/category/add', payload),
  updateCategory: (payload: Record<string, unknown>) => post<boolean>('/category/update', payload),
  deleteCategory: (id: number) => post<boolean>('/category/delete', { id }),

  listCoupons: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CouponVO>>('/coupon/list/page/vo', payload),
  addCoupon: (payload: Record<string, unknown>) => post<number>('/coupon/add', payload),
  updateCoupon: (payload: Record<string, unknown>) => post<boolean>('/coupon/update', payload),
  deleteCoupon: (id: number) => post<boolean>('/coupon/delete', { id }),

  listComments: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CommentVO>>('/comment/list/page/vo', payload),
  updateComment: (payload: Record<string, unknown>) => post<boolean>('/comment/update', payload),
  deleteComment: (id: number) => post<boolean>('/comment/delete', { id }),

  listRatings: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<ShopRatingVO>>('/shopRating/list/page/vo', payload),
  updateRating: (payload: Record<string, unknown>) => post<boolean>('/shopRating/update', payload),
  deleteRating: (id: number) => post<boolean>('/shopRating/delete', { id }),

  listOrders: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CouponOrderVO>>('/couponOrder/list/page/vo', payload),
  addOrder: (payload: Record<string, unknown>) => post<number>('/couponOrder/add', payload),
  updateOrder: (payload: Record<string, unknown>) => post<boolean>('/couponOrder/update', payload),
  deleteOrder: (id: number) => post<boolean>('/couponOrder/delete', { id }),

  listUserCoupons: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<UserCouponVO>>('/userCoupon/list/page/vo', payload),
  addUserCoupon: (payload: Record<string, unknown>) => post<number>('/userCoupon/add', payload),
  updateUserCoupon: (payload: Record<string, unknown>) => post<boolean>('/userCoupon/update', payload),
  deleteUserCoupon: (id: number) => post<boolean>('/userCoupon/delete', { id }),

  uploadShopImages: (shopId: number, files: File[]) => {
    const formData = new FormData();
    formData.append('shopId', String(shopId));
    files.forEach((file) => formData.append('files', file));
    return upload<ShopMediaVO[]>('/file/shop/image/upload', formData);
  },
  uploadShopVideos: (shopId: number, files: File[]) => {
    const formData = new FormData();
    formData.append('shopId', String(shopId));
    files.forEach((file) => formData.append('files', file));
    return upload<ShopMediaVO[]>('/file/shop/video/upload', formData);
  },
  deleteShopMedia: (id: number) => post<boolean>('/file/shop/media/delete', { id }),
};

export const monitorApi = {
  getOverview: (minutes: number) => get<MonitorOverview>('/monitor/overview', { minutes }),
  listTraces: (params: {
    minutes: number;
    size?: number;
    status?: string;
    route?: string;
    minDurationMs?: number;
  }) => get<TracePage>('/monitor/traces', params),
  getTraceDetail: (traceId: string) => get<TraceEvent[]>('/monitor/trace', { traceId }),
};
