import request from './request'

// ===== 用户 =====
export const login = (data) => request.post('/user/login', data)
export const register = (data) => request.post('/user/register', data)
// 短信验证码登录
export const sendSmsCode = (phone) => request.post('/user/sms/send', { phone })
export const smsLogin = (phone, code) => request.post('/user/sms/login', { phone, code })
export const getUserInfo = () => request.get('/user/info')
export const updatePreference = (data) => request.put('/user/preference', data)
export const getBalance = () => request.get('/user/balance')
export const recharge = (amount) => request.post('/user/recharge', { amount })

// ===== 商品 =====
export const getProducts = (params) => request.get('/product/list', { params })
export const getProductDetail = (id) => request.get(`/product/${id}`)
export const getBrands = () => request.get('/product/brands')
export const getHotProducts = (limit) => request.get('/product/hot', { params: { limit } })
export const getByStyle = (styleTag, limit) => request.get(`/product/style/${styleTag}`, { params: { limit } })
export const saveProduct = (data) => request.post('/product/save', data)
export const deleteProduct = (id) => request.delete(`/product/${id}`)

// ===== 推荐 =====
export const getHomeRecommend = (userId, limit) => request.get('/recommend/home', { params: { userId, limit } })
export const dismissRecommendation = (productId) => request.put('/recommend/dismiss/' + productId)
export const getSimilar = (productId, limit) => request.get('/recommend/similar', { params: { productId, limit } })
export const getStyleRecommend = (styleTag, limit) => request.get('/recommend/style', { params: { styleTag, limit } })
export const getHotRecommend = (limit) => request.get('/recommend/hot', { params: { limit } })

// ===== 购物车 =====
export const addCart = (data) => request.post('/order/cart/add', data)
export const updateCartQuantity = (userId, cartId, quantity) =>
  request.post('/order/cart/quantity', { userId, cartId, quantity })
export const getCart = (userId) => request.get('/order/cart/list', { params: { userId } })
export const removeCart = (userId, id) => request.delete(`/order/cart/${id}`, { params: { userId } })

// ===== 订单 =====
export const createOrder = (data) => request.post('/order/create', data)
export const getOrders = (userId) => request.get('/order/list', { params: { userId } })
export const getOrderItems = (orderId) => request.get('/order/items/' + orderId)
export const subscribeStoreAlert = (data) => request.put('/order/alerts', data)
export const getShopFollowing = (id) => request.get('/order/alerts/shop/' + id)
export const setShopFollowing = (id, following) => request.put('/order/alerts/shop/' + id, null, { params: { following } })
export const getOrderReturns = (seller) => request.get('/order/returns', { params: { seller } })
export const requestOrderReturn = (itemId, reason) => request.post('/order/returns', { itemId, reason })
export const updateOrderReturn = (id, type, detail) => request.put('/order/returns/' + id, { type, detail })
export const payOrder = (data) => request.post('/order/pay', data)

// ===== 行为 =====
export const recordBehavior = (data) => request.post('/order/behavior', data)

// ===== 消息通知 =====
export const getMessages = (userId, type) =>
  request.get('/message/list', { params: { userId, type: type ?? undefined } })
export const getMessageUnread = (userId) => request.get('/message/unread', { params: { userId } })
export const readMessage = (id) => request.post(`/message/read/${id}`)
export const readAllMessages = (userId) => request.post('/message/read-all', null, { params: { userId } })
// 管理员推送消息给指定用户（type: 0系统通知 1优惠券 2活动）
export const adminPushMessage = (data) => request.post('/message/admin/push', data)
// 管理员群发消息给所有用户
export const adminBroadcast = (data) => request.post('/message/admin/broadcast', data)
// 管理员查看自己发过的推送
export const adminSentMessages = (operatorId) => request.get('/message/admin/sent', { params: { operatorId } })

// ===== 好友聊天 =====
export const getFriends = (userId) => request.get('/chat/friends', { params: { userId } })
export const sendChatMessage = (data) => request.post('/chat/send', data)
export const getConversation = (userId, friendId) => request.get('/chat/conversation', { params: { userId, friendId } })
export const getChatUnread = (userId) => request.get('/chat/unread', { params: { userId } })

// ===== 好友关系（搜索 / 申请 / 同意 / 删除）=====
export const searchUsers = (userId, keyword) =>
  request.get('/friend/search', { params: { userId, keyword } })
export const sendFriendRequest = (data) => request.post('/friend/request', data)
export const getFriendRequests = (userId) => request.get('/friend/requests', { params: { userId } })
export const getOutgoingRequests = (userId) => request.get('/friend/requests/outgoing', { params: { userId } })
export const acceptFriendRequest = (userId, requestId) =>
  request.post('/friend/accept', { userId, requestId })
export const rejectFriendRequest = (userId, requestId) =>
  request.post('/friend/reject', { userId, requestId })
export const removeFriend = (userId, friendId) =>
  request.delete('/friend/remove', { params: { userId, friendId } })

// ===== AI聊天 =====
export const getAiHistory = (userId) => request.get('/ai/history', { params: { userId } })
export const sendAiChat = (data) => request.post('/ai/chat', data)
export const clearAiHistory = (userId) => request.post('/ai/clear', null, { params: { userId } })
// 仅做商品召回、不调用大模型：用于渲染 AI 推荐的真实商品卡片
export const retrieveAiProducts = (message) => request.get('/ai/retrieve', { params: { message } })

// ===== 收藏 =====
export const getFavorites = (userId) => request.get('/favorite/list', { params: { userId } })
export const addFavorite = (userId, productId) => request.post('/favorite/add', { userId, productId })
export const removeFavorite = (userId, productId) => request.delete('/favorite/remove', { params: { userId, productId } })
export const checkFavorite = (userId, productId) => request.get('/favorite/check', { params: { userId, productId } })

// ===== 限量发售 Drop =====
export const getDrops = (status) => request.get('/drop/list', { params: { status } })
export const checkDrop = (dropId, userId) => request.get('/drop/check', { params: { dropId, userId } })
export const getMyDrops = (userId) => request.get('/drop/my', { params: { userId } })
export const participateDrop = (dropId, userId) => request.post('/drop/participate', { dropId, userId })

// ===== 鉴定与溯源 =====
export const verifyCert = (certNo) => request.get('/cert/verify', { params: { certNo } })
export const getCertSummary = (productId) => request.get('/cert/summary', { params: { productId } })
export const getCertList = (productId) => request.get('/cert/list', { params: { productId } })
export const issueCertsAll = () => request.post('/cert/issue-all')
export const issueCert = (data) => request.post('/cert/issue', data)

// ===== 求购 / 挂单 / 撮合（仿得物双边市场）=====
export const getMarket = (productId) => request.get('/trade/market', { params: { productId } })
export const placeAsk = (data) => request.post('/trade/ask', data)
export const placeListing = (data) => request.post('/trade/listing', data)
export const getMyAsks = (userId) => request.get('/trade/my-asks', { params: { userId } })
export const getMyListings = (userId) => request.get('/trade/my-listings', { params: { userId } })
export const cancelAsk = (userId, askId) => request.post('/trade/ask/cancel', { userId, askId })
export const getPriceTrend = (productId, days = 30) => request.get('/trade/price-trend', { params: { productId, days } })

// ===== 数据统计 =====
export const getStatsOverview = () => request.get('/stats/overview')
export const getSalesTrend = () => request.get('/stats/sales-trend')
export const getStyleDistribution = () => request.get('/stats/style-distribution')
export const getTopProducts = () => request.get('/stats/top-products')

// ===== 后台管理：用户 =====
export const adminUserList = (params) => request.get('/admin/user/list', { params })
export const adminUserUpdate = (data) => request.put('/admin/user/update', data)

// ===== 后台管理：订单 =====
export const adminOrderList = (params) => request.get('/admin/order/list', { params })
export const adminOrderStats = () => request.get('/admin/order/stats')
export const adminOrderShip = (id) => request.put(`/admin/order/ship/${id}`)
export const adminOrderStatus = (id, status) => request.put(`/admin/order/status/${id}`, null, { params: { status } })

// ===== 商品评价 =====
export const createReview = (data) => request.post('/review/create', data)
export const getReviews = (productId, params) =>
  request.get('/review/list', { params: { productId, ...params } })
export const getReviewSummary = (productId) =>
  request.get('/review/summary', { params: { productId } })
export const getMyReviews = (userId) => request.get('/review/my', { params: { userId } })
export const getReviewedProducts = (userId, orderId) =>
  request.get('/review/reviewed', { params: { userId, orderId } })
export const voteReview = (reviewId, userId, vote) =>
  request.post('/review/vote', { reviewId, userId, vote })
export const replyReview = (data) => request.post('/review/reply', data)

// ===== 物流轨迹 =====
export const getLogisticsTimeline = (orderId) =>
  request.get('/logistics/timeline', { params: { orderId } })

// ===== 优惠券 =====
export const getCouponCenter = (userId) => request.get('/coupon/center', { params: { userId } })
export const claimCoupon = (userId, templateId) => request.post('/coupon/claim', { userId, templateId })
export const getMyCoupons = (userId, status) => request.get('/coupon/my', { params: { userId, status } })
export const getAvailableCoupons = (userId, orderAmount, styleTags) =>
  request.get('/coupon/available', { params: { userId, orderAmount, styleTags } })
export const cancelOrder = (userId, orderId) => request.post('/order/cancel', { userId, orderId })
// ===== 尺码助手 =====
export const getSizeChart = (productId) => request.get('/size/chart', { params: { productId } })
export const getSizeRecommend = (productId, params) =>
  request.get('/size/recommend', { params: { productId, ...params } })
export const updateBody = (data) => request.put('/user/body', data)

// ===== 晒物社区 =====
export const getPostFeed = (params) => request.get('/post/feed', { params })
export const getProductLooks = (productId) => request.get('/post/feed/product/' + productId)
export const getPostDetail = (id, userId) => request.get('/post/detail/' + id, { params: { userId } })
export const createPost = (data) => request.post('/post/create', data)
export const likePost = (id, userId) => request.post('/post/like/' + id, { userId })
export const commentPost = (id, userId, content) => request.post('/post/comment/' + id, { userId, content })
export const getMyPosts = (userId) => request.get('/post/my', { params: { userId } })
export const deletePost = (id, userId) => request.delete('/post/' + id, { params: { userId } })

// ===== 数据看板 =====
export const getDashboard = () => request.get('/stats/dashboard')
// ===== 用户自主上架（C2C 出售）=====
export const getListingOptions = () => request.get('/listing/options')
export const publishListing = (data) => request.post('/listing/publish', data)
export const getMyProducts = (userId) => request.get('/listing/my', { params: { userId } })
export const setListingStatus = (userId, productId, status) =>
  request.post('/listing/status', { userId, productId, status })
// ===== 卖家视角（我卖出的）=====
export const getSoldOrders = (sellerId) => request.get('/order/sold', { params: { sellerId } })
export const shipOrder = (sellerId, orderId) => request.post('/order/ship', { sellerId, orderId })
export const confirmReceive = (userId, orderId) => request.post('/order/confirm', { userId, orderId })
// ===== 店铺 =====
export const getShopList = () => request.get('/shop/list')
export const getShopDetail = (id, sort) => request.get('/shop/' + id, { params: { sort } })
export const getShopByProduct = (productId) => request.get('/shop/by-product/' + productId)
// ===== 收货地址 =====
export const getAddressList = (userId) => request.get('/address/list', { params: { userId } })
export const createAddress = (data) => request.post('/address/create', data)
export const updateAddress = (data) => request.put('/address/update', data)
export const deleteAddress = (id, userId) => request.delete('/address/' + id, { params: { userId } })
export const setDefaultAddress = (userId, id) => request.post('/address/default', { userId, id })

// ===== 开店申请 =====
export const applyShop = (data) => request.post('/shop-apply/apply', data)
export const getMyApplies = (userId) => request.get('/shop-apply/my', { params: { userId } })
export const getApplyList = (status) => request.get('/shop-apply/admin/list', { params: { status } })
export const auditApply = (applyId, pass, reason) =>
  request.post('/shop-apply/admin/audit', { applyId, pass, reason })
export const getMyShop = (userId) => request.get('/shop-apply/my-shop', { params: { userId } })

// ===== 商家营销 =====
export const getCouponPresets = () => request.get('/merchant/coupon-presets')
export const issueCoupon = (data) => request.post('/merchant/coupon/issue', data)
export const getMerchantCoupons = (ownerId) => request.get('/merchant/coupon/my', { params: { ownerId } })
export const setMerchantCouponStatus = (ownerId, templateId, status) =>
  request.post('/merchant/coupon/status', { ownerId, templateId, status })
export const getMerchantProducts = (ownerId) => request.get('/merchant/products', { params: { ownerId } })
export const createActivity = (data) => request.post('/merchant/activity/create', data)
export const getMerchantActivities = (ownerId) => request.get('/merchant/activity/my', { params: { ownerId } })
export const closeActivity = (ownerId, activityId) =>
  request.post('/merchant/activity/close', { ownerId, activityId })

// ===== 商家订单审核 =====
export const auditOrder = (sellerId, orderId, pass, remark) =>
  request.post('/order/audit', { sellerId, orderId, pass, remark })
export const getPendingAudit = (sellerId) => request.get('/order/pending-audit', { params: { sellerId } })
// ===== 管理员：平台券与抽签管理 =====
export const getAdminCouponPresets = () => request.get('/merchant/admin/coupon-presets')
export const adminIssueCoupon = (data) => request.post('/merchant/admin/coupon/issue', data)
export const getAdminCouponList = () => request.get('/merchant/admin/coupon/list')
export const adminSetCouponStatus = (templateId, status) =>
  request.post('/merchant/admin/coupon/status', { templateId, status })

export const getDroppableProducts = () => request.get('/drop/admin/products')
export const getDropAdminList = () => request.get('/drop/admin/list')
export const createDrop = (data) => request.post('/drop/admin/create', data)
export const closeDrop = (dropId) => request.post('/drop/admin/close', { dropId })
export const getDropResult = (id, userId) => request.get('/drop/result/' + id, { params: { userId } })
export const adminDrawDrop = (dropId) => request.post('/drop/admin/draw', { dropId })

// ===== 企业（品牌方）=====
export const getEnterpriseList = () => request.get('/enterprise/list')
export const getEnterpriseDetail = (id) => request.get(/enterprise/ + id)
// 企业接口：身份由网关注入（X-User-Id），前端不再传 userId，避免伪造
export const submitIdle = (data) => request.post('/enterprise/idle/submit', data)
export const getMyIdle = () => request.get('/enterprise/my-idle')
export const withdrawIdle = (auditId) => request.post('/enterprise/idle/withdraw', { auditId })
export const updateIdleFulfilment = (auditId, returnTracking) =>
  request.put('/enterprise/idle/fulfilment', { auditId, returnTracking })
export const getEnterpriseIdleList = (status) =>
  request.get('/enterprise/idle/list', { params: { status } })
export const auditIdle = (auditId, pass, remark) =>
  request.post('/enterprise/idle/audit', { auditId, pass, remark })
export const getEnterpriseProducts = () => request.get('/enterprise/product/my')
export const createEnterpriseProduct = (data) => request.post('/enterprise/product/create', data)
export const deleteEnterpriseProduct = (productId) =>
  request.post('/enterprise/product/delete', { productId })
export const setEnterpriseProductStatus = (productId, status) =>
  request.post('/enterprise/product/status', { productId, status })
export const getEnterpriseStats = () => request.get('/enterprise/stats')
// ===== 评价资格与内容检查 =====
export const checkReviewEligibility = (userId, productId) =>
  request.get('/review/check', { params: { userId, productId } })
export const checkReviewContent = (content) =>
  request.post('/review/check-content', { content })

export const markOrderArrived = (sellerId, orderId) =>
  request.post('/order/arrived', { sellerId, orderId })
