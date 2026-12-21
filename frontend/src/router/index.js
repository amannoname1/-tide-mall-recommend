import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', name: 'Home', component: () => import('../views/Home.vue') },
  { path: '/products', name: 'ProductList', component: () => import('../views/ProductList.vue') },
  { path: '/product/:id', name: 'ProductDetail', component: () => import('../views/ProductDetail.vue') },
  { path: '/login', name: 'Login', component: () => import('../views/Login.vue') },
  { path: '/register', name: 'Register', component: () => import('../views/Register.vue') },
  { path: '/cart', name: 'Cart', component: () => import('../views/Cart.vue'), meta: { requiresAuth: true } },
  { path: '/pay/:orderId', name: 'Pay', component: () => import('../views/Pay.vue'), meta: { requiresAuth: true } },
  { path: '/orders', name: 'Orders', component: () => import('../views/Orders.vue'), meta: { requiresAuth: true } },
  { path: '/returns', name: 'Returns', component: () => import('../views/Returns.vue'), meta: { requiresAuth: true } },
  { path: '/profile', name: 'Profile', component: () => import('../views/Profile.vue'), meta: { requiresAuth: true } },
  { path: '/messages', name: 'Message', component: () => import('../views/Message.vue'), meta: { requiresAuth: true } },
  { path: '/chat', name: 'Chat', component: () => import('../views/Chat.vue'), meta: { requiresAuth: true } },
  { path: '/ai', name: 'AiChat', component: () => import('../views/AiChat.vue'), meta: { requiresAuth: true } },
  { path: '/favorites', name: 'Favorites', component: () => import('../views/Favorites.vue'), meta: { requiresAuth: true } },
  // 趋势分析属于经营数据，仅管理员可见（与经营看板同级别）
  { path: '/trends', name: 'Trends', component: () => import('../views/Trends.vue'), meta: { requiresAuth: true, requiresAdmin: true } },
  { path: '/drops', name: 'Drops', component: () => import('../views/Drops.vue') },
  // 正品鉴定验证：公开页面，无需登录（买家拿到实物即可验真）
  { path: '/cert', name: 'CertVerify', component: () => import('../views/CertVerify.vue') },
  { path: '/my-trade', name: 'MyTrade', component: () => import('../views/MyTrade.vue'), meta: { requiresAuth: true } },
  // 优惠券：领券中心公开可看；券包需登录
  { path: '/coupons', name: 'CouponCenter', component: () => import('../views/CouponCenter.vue') },
  { path: '/my-coupons', name: 'MyCoupons', component: () => import('../views/MyCoupons.vue'), meta: { requiresAuth: true } },
  // 晒物社区：公开可浏览
  { path: '/feed', name: 'Feed', component: () => import('../views/Feed.vue') },
  // 店铺：点进商家看全店商品
  { path: '/shops', name: 'Shops', component: () => import('../views/Shops.vue') },
  { path: '/shop/:id', name: 'Shop', component: () => import('../views/Shop.vue') },
  // 出售：上架表单与我的上架
  { path: '/sell', name: 'Sell', component: () => import('../views/Sell.vue'), meta: { requiresAuth: true } },
  { path: '/my-listings', name: 'MyListings', component: () => import('../views/MyListings.vue'), meta: { requiresAuth: true } },
  // 卖家视角：我卖出的订单
  { path: '/sold-orders', name: 'SoldOrders', component: () => import('../views/SoldOrders.vue'), meta: { requiresAuth: true } },
  // 开店申请：普通用户申请成为商家
  { path: '/apply-shop', name: 'ApplyShop', component: () => import('../views/ApplyShop.vue'), meta: { requiresAuth: true } },
  // 商家中心：仅商家(role=2)可进
  { path: '/merchant', name: 'Merchant', component: () => import('../views/Merchant.vue'), meta: { requiresAuth: true, requiresMerchant: true } },
  // 企业中心（品牌方：闲置审核 + 官方商品管理）
  { path: '/enterprise', name: 'EnterpriseCenter', component: () => import('../views/EnterpriseCenter.vue'), meta: { requiresAuth: true, requiresEnterprise: true } },
  // 个人出售闲置
  { path: '/sell-idle', name: 'SellIdle', component: () => import('../views/SellIdle.vue'), meta: { requiresAuth: true } },
  // 管理员：营销管理（平台券 + 抽签）
  { path: '/admin/marketing', name: 'Marketing', component: () => import('../views/admin/Marketing.vue'), meta: { requiresAuth: true, requiresAdmin: true } },
  // 管理员：开店审批
  { path: '/admin/shop-audit', name: 'ShopAudit', component: () => import('../views/admin/ShopAudit.vue'), meta: { requiresAuth: true, requiresAdmin: true } },
  // 经营看板：仅管理员
  { path: '/dashboard', name: 'Dashboard', component: () => import('../views/Dashboard.vue'), meta: { requiresAuth: true, requiresAdmin: true } },
  { path: '/admin', name: 'Admin', component: () => import('../views/admin/Admin.vue'), meta: { requiresAuth: true, requiresAdmin: true } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const token = localStorage.getItem('token')
  const user = JSON.parse(localStorage.getItem('user') || 'null')
  if (to.meta.requiresAuth && !token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  // 管理员专属：role 必须为 1
  if (to.meta.requiresAdmin && (!user || user.role !== 1)) {
    return { path: '/' }
  }
  // 商家专属：role 为 2（管理员也可进入查看，方便管理）
  if (to.meta.requiresMerchant && (!user || (user.role !== 2 && user.role !== 1))) {
    return { path: '/' }
  }
  // 企业专属：role 必须为 3
  if (to.meta.requiresEnterprise && (!user || user.role !== 3)) {
    return { path: '/' }
  }
})

export default router
