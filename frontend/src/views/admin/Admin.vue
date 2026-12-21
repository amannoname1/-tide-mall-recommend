<template>
  <div>
    <NavBar />
    <div class="admin-page">
      <div class="admin-header">
        <h2>ADMIN CONSOLE / 管理后台</h2>
        <el-tabs v-model="activeTab" class="admin-tabs">
          <el-tab-pane label="商品管理" name="product" />
          <el-tab-pane label="用户管理" name="user" />
          <el-tab-pane label="订单管理" name="order" />
        </el-tabs>
      </div>

      <!-- ===== 商品管理 ===== -->
      <el-card shadow="never" v-if="activeTab === 'product'">
        <div class="toolbar">
          <el-input v-model="keyword" placeholder="搜索商品" clearable style="width: 200px" @keyup.enter="loadProducts" />
          <el-button type="primary" @click="openEdit()">新增商品</el-button>
        </div>
        <el-table :data="productList" style="width: 100%">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column label="商品" min-width="220">
            <template #default="{ row }">
              <div class="goods-cell">
                <el-image :src="row.image" fit="cover" class="goods-img">
                  <template #error><div class="img-error">TIDE</div></template>
                </el-image>
                <div>
                  <div class="goods-name">{{ row.name }}</div>
                  <div class="goods-style">{{ row.styleTag }} · {{ row.category }}</div>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="price" label="价格" width="100">
            <template #default="{ row }">¥{{ row.price }}</template>
          </el-table-column>
          <el-table-column prop="stock" label="库存" width="80" />
          <el-table-column prop="sales" label="销量" width="80" />
          <el-table-column prop="isHot" label="热门" width="80">
            <template #default="{ row }">
              <el-tag v-if="row.isHot === 1" type="danger" size="small">HOT</el-tag>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160">
            <template #default="{ row }">
              <el-button size="small" @click="openEdit(row)">编辑</el-button>
              <el-button size="small" type="danger" @click="removeProduct(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination background layout="prev, pager, next" :total="productTotal" :page-size="size"
                         :current-page="page" @current-change="onProductPage" />
        </div>
      </el-card>

      <!-- ===== 用户管理 ===== -->
      <el-card shadow="never" v-if="activeTab === 'user'">
        <div class="toolbar">
          <el-input v-model="userKeyword" placeholder="搜索用户名/昵称" clearable style="width: 200px" @keyup.enter="loadUsers" />
          <el-button type="primary" @click="loadUsers">刷新</el-button>
        </div>
        <el-table :data="userList" style="width: 100%">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="username" label="用户名" width="120" />
          <el-table-column prop="nickname" label="昵称" width="120" />
          <el-table-column prop="phone" label="手机号" width="130" />
          <el-table-column label="余额" width="100">
            <template #default="{ row }">¥{{ row.balance || 0 }}</template>
          </el-table-column>
          <el-table-column label="角色" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.role === 1" type="danger" size="small">管理员</el-tag>
              <el-tag v-else type="info" size="small">普通用户</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="styleTags" label="偏好风格" min-width="120" />
          <el-table-column prop="createdAt" label="注册时间" width="170" />
          <el-table-column label="操作" width="140">
            <template #default="{ row }">
              <el-button size="small" @click="toggleRole(row)">
                {{ row.role === 1 ? '取消管理员' : '设为管理员' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination background layout="prev, pager, next" :total="userTotal" :page-size="size"
                         :current-page="userPage" @current-change="onUserPage" />
        </div>
      </el-card>

      <!-- ===== 订单管理 ===== -->
      <el-card shadow="never" v-if="activeTab === 'order'">
        <div class="toolbar">
          <el-select v-model="orderStatus" placeholder="全部状态" clearable style="width: 140px" @change="loadOrders">
            <el-option label="待付款" :value="0" />
            <el-option label="已付款" :value="1" />
            <el-option label="已发货" :value="2" />
            <el-option label="已完成" :value="3" />
            <el-option label="已取消" :value="4" />
          </el-select>
          <el-button type="primary" @click="loadOrders">刷新</el-button>
          <div class="order-stats">
            <span>总订单: {{ orderStats.total || 0 }}</span>
            <span>已付款: {{ orderStats.paid || 0 }}</span>
            <span>已发货: {{ orderStats.shipped || 0 }}</span>
            <span>已完成: {{ orderStats.completed || 0 }}</span>
          </div>
        </div>
        <el-table :data="orderList" style="width: 100%">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="orderNo" label="订单号" width="180" />
          <el-table-column prop="userId" label="用户ID" width="80" />
          <el-table-column label="商品" min-width="200">
            <template #default="{ row }">
              <div v-for="item in row.items" :key="item.id" class="order-item">
                {{ item.productName }} × {{ item.quantity }}
              </div>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="100">
            <template #default="{ row }">¥{{ row.totalAmount }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="下单时间" width="170" />
          <el-table-column label="操作" width="140">
            <template #default="{ row }">
              <el-button v-if="row.status === 1" size="small" type="primary" @click="shipOrder(row)">发货</el-button>
              <el-button v-if="row.status === 2" size="small" type="success" @click="completeOrder(row)">完成</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination background layout="prev, pager, next" :total="orderTotal" :page-size="size"
                         :current-page="orderPage" @current-change="onOrderPage" />
        </div>
      </el-card>
    </div>

    <!-- 商品编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑商品' : '新增商品'" width="560px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="副标题"><el-input v-model="form.subtitle" /></el-form-item>
        <el-form-item label="风格">
          <el-select v-model="form.styleTag">
            <el-option v-for="s in styles" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="分类"><el-input v-model="form.category" /></el-form-item>
        <el-form-item label="价格"><el-input-number v-model="form.price" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="原价"><el-input-number v-model="form.originalPrice" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="库存"><el-input-number v-model="form.stock" :min="0" /></el-form-item>
        <el-form-item label="品牌ID"><el-input-number v-model="form.brandId" :min="1" /></el-form-item>
        <el-form-item label="图片URL"><el-input v-model="form.image" placeholder="可留空，使用占位图" /></el-form-item>
        <el-form-item label="详情"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="热门">
          <el-switch v-model="form.isHot" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitProduct">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { toast } from '../../utils/toast'
import NavBar from '../../components/NavBar.vue'
import { getProducts, saveProduct, deleteProduct, adminUserList, adminUserUpdate, adminOrderList, adminOrderStats, adminOrderShip, adminOrderStatus } from '../../api'

const activeTab = ref('product')
const styles = ['国潮', '街头', '机能', '日系', '复古', '未来感', '极简']
const size = ref(10)

// ===== 商品管理 =====
const productList = ref([])
const productTotal = ref(0)
const page = ref(1)
const keyword = ref('')
const dialogVisible = ref(false)
const form = reactive({
  id: null, name: '', subtitle: '', styleTag: '国潮', category: '',
  price: 0, originalPrice: null, stock: 100, brandId: 1,
  image: '', description: '', isHot: 0
})

async function loadProducts() {
  const res = await getProducts({ page: page.value, size: size.value, keyword: keyword.value, sort: 'sales' })
  productList.value = res.data.list
  productTotal.value = Number(res.data.total)
}
function onProductPage(p) { page.value = p; loadProducts() }
function openEdit(row) {
  if (row) Object.assign(form, row)
  else Object.assign(form, { id: null, name: '', subtitle: '', styleTag: '国潮', category: '', price: 0, originalPrice: null, stock: 100, brandId: 1, image: '', description: '', isHot: 0 })
  dialogVisible.value = true
}
async function submitProduct() {
  if (!form.name) { toast.warning('请输入商品名称'); return }
  await saveProduct(form)
  toast.success('保存成功')
  dialogVisible.value = false
  loadProducts()
}
async function removeProduct(row) {
  await ElMessageBox.confirm(`确认删除「${row.name}」？`, '删除确认', { type: 'warning' })
  await deleteProduct(row.id)
  toast.success('已删除')
  loadProducts()
}

// ===== 用户管理 =====
const userList = ref([])
const userTotal = ref(0)
const userPage = ref(1)
const userKeyword = ref('')

async function loadUsers() {
  const res = await adminUserList({ page: userPage.value, size: size.value, keyword: userKeyword.value })
  userList.value = res.data.list
  userTotal.value = Number(res.data.total)
}
function onUserPage(p) { userPage.value = p; loadUsers() }
async function toggleRole(row) {
  const newRole = row.role === 1 ? 0 : 1
  await adminUserUpdate({ id: row.id, role: newRole })
  toast.success('已更新')
  loadUsers()
}

// ===== 订单管理 =====
const orderList = ref([])
const orderTotal = ref(0)
const orderPage = ref(1)
const orderStatus = ref(null)
const orderStats = ref({})

async function loadOrders() {
  const res = await adminOrderList({ page: orderPage.value, size: size.value, status: orderStatus.value })
  orderList.value = res.data.list
  orderTotal.value = Number(res.data.total)
  const stats = await adminOrderStats()
  orderStats.value = stats.data
}
function onOrderPage(p) { orderPage.value = p; loadOrders() }
async function shipOrder(row) {
  await adminOrderShip(row.id)
  toast.success('已发货')
  loadOrders()
}
async function completeOrder(row) {
  await adminOrderStatus(row.id, 3)
  toast.success('已完成')
  loadOrders()
}
function statusText(s) {
  return ['待付款', '已付款', '已发货', '已完成', '已取消'][s] || '未知'
}
function statusType(s) {
  return ['info', 'warning', 'primary', 'success', 'danger'][s] || 'info'
}

watch(activeTab, (val) => {
  if (val === 'user') loadUsers()
  if (val === 'order') loadOrders()
  if (val === 'product') loadProducts()
})

onMounted(loadProducts)
</script>

<style scoped>
/* 管理后台：暗黑主题
   原实现为浅色页面 + 深灰文字(#666/#555)，在暗色站点里既割裂、
   又因为文字用了半透明色导致表格内容几乎看不见。 */
.admin-page {
  max-width: var(--max-w);
  margin: 0 auto;
  padding: 36px 24px 70px;
  min-height: calc(100vh - 100px);
  color: var(--text);
}
.admin-header h2 {
  margin-bottom: 18px;
  font-family: var(--font-display);
  font-size: clamp(22px, 3vw, 30px);
  letter-spacing: -0.5px;
  text-transform: uppercase;
  color: var(--text);
}
/* 标签页：暗色 + 酸性下划线 */
.admin-tabs :deep(.el-tabs__item) {
  font-size: 14.5px;
  letter-spacing: 0.5px;
  color: var(--text-2);
}
.admin-tabs :deep(.el-tabs__item.is-active) {
  color: var(--acid);
  font-weight: 700;
}
.admin-tabs :deep(.el-tabs__item:hover) {
  color: var(--acid);
}
.admin-tabs :deep(.el-tabs__active-bar) {
  background-color: var(--acid);
}
.admin-tabs :deep(.el-tabs__nav-wrap::after) {
  background-color: var(--line);
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
  gap: 12px;
}
.order-stats {
  margin-left: auto;
  display: flex;
  gap: 20px;
  font-size: 12.5px;
  color: var(--text-2);
}
.order-stats span {
  font-family: var(--font-mono);
}
.goods-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}
.goods-img {
  width: 48px;
  height: 48px;
  background: var(--ink-2);
}
.img-error {
  width: 48px;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--ink-2);
  color: var(--text-3);
  font-size: 10px;
}
.goods-name {
  font-weight: 600;
  font-size: 13px;
  color: var(--text);
}
.goods-style {
  font-size: 12px;
  color: var(--hot);
  margin-top: 2px;
}
.order-item {
  font-size: 12px;
  color: var(--text-2);
  line-height: 1.6;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}
</style>
