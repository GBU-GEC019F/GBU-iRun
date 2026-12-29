<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { CATEGORIES } from '../catalog'
import CateIcon from '../components/CateIcon.vue'
import { toast, toastError } from '../toast'
import logoUrl from '../assets/logo.png'

const route = useRoute()
const router = useRouter()

const cateId = ref(CATEGORIES.some((c) => c.id === route.query.cate) ? route.query.cate : 'takeout')
const cate = computed(() => CATEGORIES.find((c) => c.id === cateId.value) || CATEGORIES[0])

const pickup = ref(cate.value.pickup)
const desc = ref('')
const privateNote = ref('')
const tip = ref('2')
const deliveryFee = ref('2')
const productCost = ref('0')
const payPassword = ref('')
const submitting = ref(false)

const addresses = ref([])
const addressId = ref(null)
const showAddrForm = ref(false)
const newAddr = reactive({ contactName: '', contactPhone: '', detail: '', isDefault: 1 })

watch(cateId, () => {
  pickup.value = cate.value.pickup
})

const total = computed(() =>
  (Number(tip.value || 0) + Number(deliveryFee.value || 0) + Number(productCost.value || 0)).toFixed(2)
)

async function loadAddresses() {
  try {
    addresses.value = await api.addresses()
    if (addresses.value.length) {
      const exists = addresses.value.some((item) => item.id === addressId.value)
      if (!exists) addressId.value = addresses.value[0].id
    } else {
      showAddrForm.value = true
    }
  } catch (e) {
    toastError(e)
  }
}

async function submitAddress() {
  if (!newAddr.contactName.trim() || !newAddr.contactPhone.trim() || !newAddr.detail.trim()) {
    toast('请填写完整的联系人、电话和地址', 'error')
    return
  }
  try {
    await api.saveAddress({ ...newAddr })
    toast('地址已保存', 'success')
    newAddr.contactName = ''
    newAddr.contactPhone = ''
    newAddr.detail = ''
    showAddrForm.value = false
    addressId.value = null
    await loadAddresses()
  } catch (e) {
    toastError(e)
  }
}

async function submit() {
  if (!desc.value.trim()) {
    toast('请简单描述一下需要帮忙的事', 'error')
    return
  }
  if (!addressId.value) {
    toast('请选择送达地址', 'error')
    return
  }
  if (Number(tip.value || 0) > 50) {
    toast('小费最高 50 元', 'error')
    return
  }
  if (!payPassword.value) {
    toast('请输入支付密码', 'error')
    return
  }
  const payload = {
    type: cate.value.type,
    taskSpecs: JSON.stringify({ category: cate.value.id, categoryName: cate.value.name }),
    publicDesc: desc.value.trim(),
    privateNote: privateNote.value.trim(),
    tip: Number(tip.value || 0),
    deliveryFee: Number(deliveryFee.value || 0),
    productCost: Number(productCost.value || 0),
    pickupAddress: pickup.value.trim() || '无需取件',
    deliveryAddressId: addressId.value,
    payPassword: payPassword.value,
    expireMinutes: 120
  }
  if (cate.value.subType) payload.subType = cate.value.subType

  submitting.value = true
  try {
    await api.publish(payload)
    toast('发布成功，费用已托管', 'success')
    router.replace('/orders')
  } catch (e) {
    toastError(e)
  } finally {
    submitting.value = false
  }
}

onMounted(loadAddresses)
</script>

<template>
  <div class="page">
    <div class="hero" style="padding-bottom: 44px">
      <div class="hero-row">
        <img class="brand-logo" :src="logoUrl" alt="GBU" />
        <div>
          <div class="brand-title">发布跑腿订单</div>
          <div class="brand-sub">选择地点 · 填写需求 · 托管费用</div>
        </div>
      </div>
    </div>

    <div class="body">
      <div class="sheet">
        <div class="section-title">跑腿地点</div>
        <div class="cates" style="margin-top: 12px">
          <button
            v-for="item in CATEGORIES"
            :key="item.id"
            class="cate"
            :class="{ active: cateId === item.id }"
            @click="cateId = item.id"
          >
            <span class="cate-ico"><CateIcon :name="item.id" :size="24" /></span>
            <span class="cate-name">{{ item.name }}</span>
          </button>
        </div>
        <div class="hint" style="margin-top: 10px; text-align: center">{{ cate.desc }}</div>
      </div>

      <div class="sheet">
        <div class="section-title">取件与送达</div>
        <div class="field" style="margin-top: 12px">
          <label>取件地点 <em>可修改，如具体档口</em></label>
          <input v-model="pickup" class="input" :placeholder="cate.pickup || '无需取件可留空'" />
        </div>

        <div class="field">
          <label>送达地址</label>
          <div v-for="addr in addresses" :key="addr.id" class="addr" :class="{ active: addressId === addr.id }" @click="addressId = addr.id">
            <div class="addr-main">
              <b>{{ addr.contactName }}</b>{{ addr.contactPhone }}
              <span v-if="addr.isDefault === 1" class="addr-tag">默认</span>
              <div>{{ addr.detail }}</div>
            </div>
          </div>
          <button class="btn btn-ghost btn-sm" style="align-self: flex-start" @click="showAddrForm = !showAddrForm">
            {{ showAddrForm ? '收起新增地址' : '+ 新增收货地址' }}
          </button>
        </div>

        <div v-if="showAddrForm" class="sheet" style="box-shadow: none; background: #fafaff; border: 1px dashed #e0defa">
          <div class="field">
            <label>联系人</label>
            <input v-model="newAddr.contactName" class="input" placeholder="收货人姓名" />
          </div>
          <div class="field">
            <label>联系电话</label>
            <input v-model="newAddr.contactPhone" class="input" placeholder="手机号" />
          </div>
          <div class="field" style="margin-bottom: 10px">
            <label>详细地址</label>
            <input v-model="newAddr.detail" class="input" placeholder="如：3 号宿舍楼 501 室" />
          </div>
          <button class="btn btn-sm btn-full" @click="submitAddress">保存地址</button>
        </div>
      </div>

      <div class="sheet">
        <div class="section-title">需求说明</div>
        <div class="field" style="margin-top: 12px">
          <label>公开描述 <em>跑腿员可见</em></label>
          <textarea v-model="desc" class="input" placeholder="如：一份麻辣香锅，微辣，到了敲门" />
        </div>
        <div class="field">
          <label>私密备注 <em>仅接单员可见</em></label>
          <input v-model="privateNote" class="input" placeholder="如：取件码 12-3-4567" />
        </div>
      </div>

      <div class="sheet">
        <div class="section-title">费用设置</div>
        <div class="grid2" style="margin-top: 12px">
          <div class="field">
            <label>小费 <em>0 ~ 50</em></label>
            <input v-model="tip" class="input" type="number" min="0" max="50" step="0.5" />
          </div>
          <div class="field">
            <label>配送费</label>
            <input v-model="deliveryFee" class="input" type="number" min="0" step="0.5" />
          </div>
        </div>
        <div class="field">
          <label>预估商品费 <em>代购类填写，可 0</em></label>
          <input v-model="productCost" class="input" type="number" min="0" step="0.5" />
        </div>

        <div class="total-bar">
          <span>合计托管金额（小费 + 配送费 + 商品费）</span>
          <b>¥{{ total }}</b>
        </div>

        <div class="field" style="margin-bottom: 12px">
          <label>支付密码</label>
          <input v-model="payPassword" class="input" type="password" placeholder="请输入支付密码" />
        </div>

        <button class="btn btn-full" :disabled="submitting" @click="submit">
          {{ submitting ? '发布中...' : `发布订单 · 托管 ¥${total}` }}
        </button>
      </div>
    </div>
  </div>
</template>
