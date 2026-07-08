<template>
  <span>{{ formatMoney(amount) }}</span>
</template>

<script setup>
import { formatMoney } from '@/utils/money'

defineProps({
  amount: { type: Number, default: 0 },
})
</script>
