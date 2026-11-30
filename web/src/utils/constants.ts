export interface OptionItem {
  label: string;
  value: number | string;
  type?: string;
}

export interface DashboardMenuItem {
  label: string;
  path: string;
  roles: string[];
  section: 'user' | 'merchant' | 'admin';
}

export const ROLE_OPTIONS: OptionItem[] = [
  { label: '普通用户', value: 'user' },
  { label: '店长', value: 'manager' },
  { label: '管理员', value: 'admin' },
];

export const USER_STATUS_OPTIONS: OptionItem[] = [
  { label: '正常', value: 0, type: 'success' },
  { label: '禁用', value: 1, type: 'danger' },
];

export const SHOP_BUSINESS_STATUS_OPTIONS: OptionItem[] = [
  { label: '歇业中', value: 0, type: 'info' },
  { label: '营业中', value: 1, type: 'success' },
];

export const SHOP_AUDIT_STATUS_OPTIONS: OptionItem[] = [
  { label: '待审核', value: 0, type: 'warning' },
  { label: '已通过', value: 1, type: 'success' },
  { label: '已驳回', value: 2, type: 'danger' },
];

export const COUPON_TYPE_OPTIONS: OptionItem[] = [
  { label: '普通券', value: 0, type: 'info' },
  { label: '团购券', value: 1, type: 'success' },
  { label: '秒杀券', value: 2, type: 'danger' },
];

export const COUPON_STATUS_OPTIONS: OptionItem[] = [
  { label: '已下架', value: 0, type: 'info' },
  { label: '已上架', value: 1, type: 'success' },
  { label: '审核中', value: 2, type: 'warning' },
];

export const COMMENT_STATUS_OPTIONS: OptionItem[] = [
  { label: '正常展示', value: 0, type: 'success' },
  { label: '已隐藏', value: 1, type: 'info' },
  { label: '待审核', value: 2, type: 'warning' },
];

export const ORDER_STATUS_OPTIONS: OptionItem[] = [
  { label: '待支付', value: 0, type: 'warning' },
  { label: '已支付', value: 1, type: 'success' },
  { label: '已取消', value: 2, type: 'info' },
  { label: '已完成', value: 3, type: 'success' },
  { label: '已退款', value: 4, type: 'danger' },
];

export const USER_COUPON_STATUS_OPTIONS: OptionItem[] = [
  { label: '未使用', value: 0, type: 'success' },
  { label: '已使用', value: 1, type: 'info' },
  { label: '已过期', value: 2, type: 'warning' },
  { label: '已退款', value: 3, type: 'danger' },
];

export const PAY_TYPE_OPTIONS = [
  { label: '微信支付', value: 'wechat' },
  { label: '支付宝', value: 'alipay' },
];

export const SHOP_SORT_OPTIONS = [
  { label: '综合排序', value: { sortField: 'id', sortOrder: 'descend' } },
  { label: '评分优先', value: { sortField: 'avgScore', sortOrder: 'descend' } },
  { label: '人气优先', value: { sortField: 'viewCount', sortOrder: 'descend' } },
  { label: '收藏优先', value: { sortField: 'favoriteCount', sortOrder: 'descend' } },
];

export const USER_CENTER_LINKS: DashboardMenuItem[] = [
  { label: '个人主页', path: '/dashboard/profile', roles: ['user', 'manager', 'admin'], section: 'user' },
  { label: '我的收藏', path: '/dashboard/favorites', roles: ['user', 'manager', 'admin'], section: 'user' },
  { label: '我的券包', path: '/dashboard/coupons', roles: ['user', 'manager', 'admin'], section: 'user' },
  { label: '我的订单', path: '/dashboard/orders', roles: ['user', 'manager', 'admin'], section: 'user' },
  { label: '资料设置', path: '/dashboard/settings', roles: ['user', 'manager', 'admin'], section: 'user' },
];

export const MERCHANT_CENTER_LINKS: DashboardMenuItem[] = [
  { label: '商家首页', path: '/dashboard/merchant', roles: ['manager', 'admin'], section: 'merchant' },
  { label: '门店总览', path: '/dashboard/merchant/shops', roles: ['manager', 'admin'], section: 'merchant' },
  { label: '活动与券', path: '/dashboard/merchant/campaigns', roles: ['manager', 'admin'], section: 'merchant' },
  { label: '评价反馈', path: '/dashboard/merchant/feedback', roles: ['manager', 'admin'], section: 'merchant' },
  { label: '素材中心', path: '/dashboard/merchant/media', roles: ['manager', 'admin'], section: 'merchant' },
];

export const ADMIN_CENTER_LINKS: DashboardMenuItem[] = [
  { label: '平台首页', path: '/dashboard/admin', roles: ['admin'], section: 'admin' },
  { label: '用户管理', path: '/dashboard/admin/users', roles: ['admin'], section: 'admin' },
  { label: '店铺管理', path: '/dashboard/admin/shops', roles: ['admin'], section: 'admin' },
  { label: '券活动', path: '/dashboard/admin/coupons', roles: ['admin'], section: 'admin' },
  { label: '订单管理', path: '/dashboard/admin/orders', roles: ['admin'], section: 'admin' },
  { label: '运营数据', path: '/dashboard/admin/ops', roles: ['admin'], section: 'admin' },
  { label: '链路监控', path: '/dashboard/admin/monitor', roles: ['admin'], section: 'admin' },
];

export const DASHBOARD_MENU = [...USER_CENTER_LINKS, ...MERCHANT_CENTER_LINKS, ...ADMIN_CENTER_LINKS];

export const CITY_OPTIONS = ['北京', '上海', '广州', '深圳', '杭州', '成都'];

export function getDashboardMenuByRole(role?: string) {
  const currentRole = role || 'user';
  return DASHBOARD_MENU.filter((item) => item.roles.includes(currentRole));
}
