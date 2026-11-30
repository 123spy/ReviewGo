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
  ShopRatingVO,
  ShopVO,
  UserCouponVO,
  UserVO,
} from '@/types/models';
import { get, post } from './http';

export const authApi = {
  getCurrentUser: () => get<UserVO>('/user/get/login', undefined, { silent: true }),
  login: (payload: LoginRequest) => post<UserVO>('/user/login', payload),
  loginByPhone: (payload: PhoneLoginRequest) => post<UserVO>('/user/login/phone', payload),
  register: (payload: RegisterRequest) => post<number>('/user/register', payload),
  sendSmsCode: (phone: string) => post<boolean>('/sms/send', { phone }),
  logout: () => post<number>('/user/logout'),
};

export const commonApi = {
  getCategories: () => get<CategoryVO[]>('/category/get/all'),
};

export const shopApi = {
  getHotShops: () => get<ShopVO[]>('/shop/hot/rating'),
  getNearShops: (payload: { longitude: number; latitude: number; distance: number; categoryId?: number }) =>
    post<ShopVO[]>('/shop/near', payload),
  listShops: (payload: PageQuery & Record<string, unknown>) => post<PageResult<ShopVO>>('/shop/list/page/vo', payload),
  getShopDetail: (id: number) => get<ShopVO>('/shop/get/vo', { id }),
  listCoupons: (payload: PageQuery & Record<string, unknown>) => post<PageResult<CouponVO>>('/coupon/list/page/vo', payload),
  listComments: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CommentVO>>('/comment/list/page/vo', payload),
  listRatings: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<ShopRatingVO>>('/shopRating/list/page/vo', payload),
  listFavorites: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<FavoriteVO>>('/favorite/list/page/vo', payload),
  submitFavorite: (payload: { shopId: number }) => post<number>('/favorite/submit', payload),
  revokeFavorite: (id: number) => post<boolean>('/favorite/revoke', { id }),
};

export const orderApi = {
  listOrders: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<CouponOrderVO>>('/couponOrder/list/page/vo', payload),
  listUserCoupons: (payload: PageQuery & Record<string, unknown>) =>
    post<PageResult<UserCouponVO>>('/userCoupon/list/page/vo', payload),
};
