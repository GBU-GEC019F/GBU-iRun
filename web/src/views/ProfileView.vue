<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { store } from '../store'
import { money } from '../catalog'
import { toast, toastError } from '../toast'

const router = useRouter()
const addresses = ref([])
const amount = ref('50')
const payPassword = ref('')
const showAddrForm = ref(false)
const newAddr = reactive({ contactName: '', contactPhone: '', detail: '', isDefault: 1 })
const hasPayPwd = ref(true)
const payPwdForm = reactive({ pwd: '', confirm: '' })
const certForm = reactive({ realName: '', studentId: '', certImageUrl: '' })
const certInput = ref(null)

const user = computed(() => store.user || {})
const runner = computed(() => store.runner)
const balance = computed(() => money(store.user && store.user.balance))
const initial = computed(() => (user.value.nickname || 'G').slice(0, 1))
const certifyText = computed(() => ['未认证', '审核中', '已认证', '已驳回'][user.value.isCertify] || '未认证')
const runnerText = computed(() => (runner.value ? ['未申请', '审核中', '已认证', '已驳回'][runner.value.verifyStatus] : '未申请'))

async function refresh() {
  try {
    const info = await api.info()
    store.setUser({ ...info, userId: info.id })
  } catch (e) {
    toastError(e)
  }
  try {
    store.setRunner(await api.runnerProfile())
  } catch (e) {
    store.setRunner(null)
  }
  try {
    addresses.value = await api.addresses()
  } catch (e) {
    addresses.value = []
  }
  try {
    hasPayPwd.value = await api.payPasswordStatus()
  } catch (e) {
    hasPayPwd.value = false
  }
}

async function savePayPassword() {
  if (!payPwdForm.pwd || payPwdForm.pwd.length < 6) {
    toast('支付密码至少 6 位', 'error')
    return
  }
  if (payPwdForm.pwd !== payPwdForm.confirm) {
    toast('两次输入的支付密码不一致', 'error')
    return
  }
  try {
    await api.setPayPassword(payPwdForm.pwd)
    toast('支付密码设置成功', 'success')
    payPwdForm.pwd = ''
    payPwdForm.confirm = ''
    hasPayPwd.value = true
  } catch (e) {
    toastError(e)
  }
}

async function onCertFile(event) {
  const file = event.target.files && event.target.files[0]
  event.target.value = ''
  if (!file) return
  try {
    const url = await api.upload(file)
    if (url) {
      certForm.certImageUrl = url
      toast('照片已上传', 'success')
    }
  } catch (e) {
    toastError(e)
  }
}

async function submitCertify() {
  if (!certForm.realName.trim() || !certForm.studentId.trim()) {
    toast('请填写真实姓名和学号', 'error')
    return
  }
  if (!certForm.certImageUrl) {
    toast('请上传学生证照片', 'error')
    return
  }
  try {
    await api.certify({ ...certForm })
    toast('认证已提交，等待管理员审核', 'success')
    await refresh()
  } catch (e) {
    toastError(e)
  }
}

async function recharge() {
  if (!amount.value || Number(amount.value) <= 0) {
    toast('请输入充值金额', 'error')
    return
  }
  if (!payPassword.value) {
    toast('请输入支付密码', 'error')
    return
  }
  try {
    await api.recharge(Number(amount.value), payPassword.value)
    toast(`充值成功 ¥${money(amount.value)}`, 'success')
    payPassword.value = ''
    await refresh()
  } catch (e) {
    toastError(e)
  }
}

async function applyRunner() {
  try {
    await api.runnerApply()
    toast('申请已提交，等待管理员审核', 'success')
    await refresh()
  } catch (e) {
    toastError(e)
  }
}

async function toggleOnline() {
  if (!runner.value) return
  try {
    if (runner.value.isOnline === 1) {
      await api.runnerOffline()
      toast('已下线，停止接单', 'success')
    } else {
      await api.runnerOnline()
      toast('已上线，可以接单了', 'success')
    }
    await refresh()
  } catch (e) {
    toastError(e)
  }
}

async function saveAddr() {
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
    addresses.value = await api.addresses()
  } catch (e) {
    toastError(e)
  }
}

async function logout() {
  try {
    await api.logout()
  } catch (e) {
    /* 忽略 */
  }
  store.logout()
  router.replace('/login')
}

onMounted(refresh)
</script>

<template>
  <div class="page">
    <div class="hero" style="padding-bottom: 52px">
      <div class="profile-head">
        <div class="avatar">
          <img v-if="user.avatarUrl" :src="user.avatarUrl" alt="avatar" />
          <span v-else>{{ initial }}</span>
        </div>
        <div>
          <div class="profile-name">{{ user.nickname || '同学' }}</div>
          <div class="profile-sub">
            {{ user.username || '—' }} · 实名{{ certifyText }}
          </div>
        </div>
      </div>
    </div>

    <div class="body">
      <div class="sheet">
        <div class="section-title">账户余额</div>
        <div class="price" style="font-size: 28px; margin: 12px 0 4px">
          <small>¥</small>{{ balance }}
        </div>
        <div class="hint">下单时从余额托管，取消订单自动退回。</div>
        <template v-if="!hasPayPwd">
          <div class="hint" style="margin-top: 12px">首次使用请先设置支付密码，用于下单与充值</div>
          <div class="amount-row" style="margin-top: 10px">
            <input v-model="payPwdForm.pwd" class="input" type="password" placeholder="设置支付密码（6位）" />
            <input v-model="payPwdForm.confirm" class="input" type="password" placeholder="确认支付密码" />
          </div>
          <button class="btn btn-full" style="margin-top: 10px" @click="savePayPassword">设置支付密码</button>
        </template>
        <template v-else-if="user.isCertify !== 2">
          <div class="hint" style="margin-top: 12px">
            实名认证审核通过后才能充值，请在下方提交实名认证资料。
          </div>
        </template>
        <template v-else>
          <div class="amount-row" style="margin-top: 14px">
            <input v-model="amount" class="input" type="number" min="1" placeholder="充值金额" />
            <input v-model="payPassword" class="input" type="password" placeholder="支付密码" />
          </div>
          <button class="btn btn-full" style="margin-top: 10px" @click="recharge">充值</button>
          <div class="hint" style="margin-top: 8px">内测阶段为模拟充值，提交后余额即时到账，不产生真实扣款。</div>
        </template>
      </div>

      <div class="sheet">
        <div class="section-title">实名认证</div>
        <div class="list-row" style="margin-top: 8px">
          <span>认证状态</span>
          <span v-if="user.isCertify === 2" class="badge-ok">已认证</span>
          <span v-else class="badge-warn">{{ certifyText }}</span>
        </div>
        <div v-if="user.isCertify === 1" class="hint" style="margin-top: 8px">
          资料审核中，管理员通过后即可发布订单并申请跑腿员。
        </div>
        <template v-else-if="user.isCertify !== 2">
          <div v-if="user.isCertify === 3 && user.certifyRemark" class="hint" style="margin-top: 8px">
            驳回原因：{{ user.certifyRemark }}
          </div>
          <div class="field" style="margin-top: 12px">
            <label>真实姓名</label>
            <input v-model="certForm.realName" class="input" placeholder="与学生证保持一致" />
          </div>
          <div class="field">
            <label>学号</label>
            <input v-model="certForm.studentId" class="input" placeholder="请输入学号" />
          </div>
          <div class="field">
            <label>学生证照片</label>
            <input ref="certInput" type="file" accept="image/*" style="display: none" @change="onCertFile" />
            <button class="btn btn-ghost btn-sm" style="align-self: flex-start" @click="certInput.click()">
              {{ certForm.certImageUrl ? '已上传，点击重新选择' : '上传学生证照片' }}
            </button>
          </div>
          <button class="btn btn-full btn-sm" @click="submitCertify">提交认证</button>
          <div class="hint" style="margin-top: 8px">提交后需管理端审核通过，才能发布订单与申请跑腿员。</div>
        </template>
      </div>

      <div class="sheet">
        <div class="section-title">跑腿员身份</div>
        <div class="list-row" style="margin-top: 8px">
          <span>认证状态</span>
          <span v-if="runner && runner.verifyStatus === 2" class="badge-ok">已认证跑腿员</span>
          <span v-else class="badge-warn">{{ runnerText }}</span>
        </div>
        <div v-if="runner" class="stat-row">
          <div class="stat">
            <b>{{ runner.creditScore ?? 100 }}</b>
            <span>信用分</span>
          </div>
          <div class="stat">
            <b>{{ runner.totalOrders ?? 0 }}</b>
            <span>累计接单</span>
          </div>
          <div class="stat">
            <b>{{ runner.currentOrders ?? 0 }}</b>
            <span>进行中</span>
          </div>
        </div>
        <div style="display: flex; gap: 10px; margin-top: 14px">
          <button v-if="!runner" class="btn btn-full" :disabled="user.isCertify !== 2" @click="applyRunner">
            {{ user.isCertify === 2 ? '申请成为跑腿员' : '需先完成实名认证' }}
          </button>
          <button
            v-else-if="runner.verifyStatus === 2"
            class="btn btn-full"
            :class="{ 'btn-ghost': runner.isOnline === 1 }"
            @click="toggleOnline"
          >
            {{ runner.isOnline === 1 ? '下线（停止接单）' : '上线（开始接单）' }}
          </button>
          <button v-else class="btn btn-full" disabled>资质审核中</button>
        </div>
        <div class="hint" style="margin-top: 10px">
          同一个账号既能下单，也能接单。上线后即可在任务大厅接单。
        </div>
      </div>

      <div class="sheet">
        <div class="section-title">我的收货地址</div>
        <div v-for="addr in addresses" :key="addr.id" class="list-row">
          <div>
            <b>{{ addr.contactName }}</b> {{ addr.contactPhone }}
            <span v-if="addr.isDefault === 1" class="addr-tag">默认</span>
            <div class="hint">{{ addr.detail }}</div>
          </div>
        </div>
        <div v-if="!addresses.length" class="hint">还没有地址，下单时会引导你添加。</div>
        <button class="btn btn-ghost btn-sm" style="margin-top: 10px" @click="showAddrForm = !showAddrForm">
          {{ showAddrForm ? '收起' : '+ 新增地址' }}
        </button>
        <div v-if="showAddrForm" style="margin-top: 12px">
          <div class="field">
            <label>联系人</label>
            <input v-model="newAddr.contactName" class="input" placeholder="收货人姓名" />
          </div>
          <div class="field">
            <label>联系电话</label>
            <input v-model="newAddr.contactPhone" class="input" placeholder="手机号" />
          </div>
          <div class="field">
            <label>详细地址</label>
            <input v-model="newAddr.detail" class="input" placeholder="如：3 号宿舍楼 501 室" />
          </div>
          <button class="btn btn-full btn-sm" @click="saveAddr">保存地址</button>
        </div>
      </div>

      <div class="sheet">
        <button class="btn btn-full btn-danger" @click="logout">退出登录</button>
      </div>
    </div>
  </div>
</template>
