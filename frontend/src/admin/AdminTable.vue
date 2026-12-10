<script setup lang="ts">
import { statusTone, type AdminRecord } from './catalog'

defineProps<{ columns: string[]; rows: AdminRecord[]; inspectable?: boolean }>()
const emit = defineEmits<{ inspect: [record: AdminRecord] }>()
</script>

<template>
  <div class="admin-table-wrap">
    <table class="admin-table">
      <thead>
        <tr><th v-for="column in columns" :key="column" scope="col">{{ column }}</th><th scope="col">状态</th><th v-if="inspectable" scope="col">操作</th></tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.id">
          <td v-for="(cell, index) in row.cells" :key="index">{{ cell }}</td>
          <td><span class="admin-status" :class="'admin-status--' + statusTone(row.status)">{{ row.status }}</span></td>
          <td v-if="inspectable"><button type="button" class="admin-text-button" :aria-label="'查看 ' + row.cells[0]" @click="emit('inspect', row)">查看</button></td>
        </tr>
        <tr v-if="!rows.length"><td class="admin-empty" :colspan="columns.length + (inspectable ? 2 : 1)">没有符合条件的记录。</td></tr>
      </tbody>
    </table>
  </div>
</template>
