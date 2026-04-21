import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import path from 'node:path'
import ts from 'typescript'

async function loadTsModule(relativePath) {
  const absolutePath = path.resolve(relativePath)
  const source = await fs.readFile(absolutePath, 'utf8')
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: {
      module: ts.ModuleKind.ESNext,
      target: ts.ScriptTarget.ES2020
    },
    fileName: absolutePath
  })

  const encoded = Buffer.from(outputText).toString('base64')
  return import(`data:text/javascript;base64,${encoded}`)
}

test('buildSubscriptionScopeOptions builds user-friendly options for table, database, and theme scopes', async () => {
  const {
    buildSubscriptionScopeOptions,
    resolveSubscriptionScopeLabel
  } = await loadTsModule('./src/pages/notification-subscription-options.ts')

  const tables = [
    {
      id: 'tbl-1',
      displayName: 'DWD 订单明细',
      schemaName: 'dwd',
      tableName: 'dwd_order_detail',
      theme: '销售域',
      databaseId: 'db-dw'
    },
    {
      id: 'tbl-2',
      displayName: '销售指标宽表',
      schemaName: 'dws',
      tableName: 'dws_sales_metric',
      theme: '经营分析',
      databaseId: 'db-dw'
    }
  ]

  const databases = [
    { id: 'db-dw', name: 'DW', serverId: 'srv-1', type: 'SQLSERVER' },
    { id: 'db-ods', name: 'ODS', serverId: 'srv-1', type: 'SQLSERVER' }
  ]

  const tableOptions = buildSubscriptionScopeOptions('TABLE', tables, databases)
  const databaseOptions = buildSubscriptionScopeOptions('DATABASE', tables, databases)
  const themeOptions = buildSubscriptionScopeOptions('THEME', tables, databases)

  assert.deepEqual(new Set(tableOptions.map((item) => item.value)), new Set(['tbl-1', 'tbl-2']))
  assert.ok(tableOptions.some((item) => item.label === 'DWD 订单明细' && item.description === 'dwd.dwd_order_detail'))

  assert.deepEqual(
    databaseOptions.map((item) => item.label),
    ['DW', 'ODS']
  )

  assert.deepEqual(
    themeOptions.map((item) => item.value),
    ['经营分析', '销售域']
  )

  assert.equal(resolveSubscriptionScopeLabel('TABLE', 'tbl-1', tables, databases), 'DWD 订单明细')
  assert.equal(resolveSubscriptionScopeLabel('DATABASE', 'db-dw', tables, databases), 'DW')
  assert.equal(resolveSubscriptionScopeLabel('THEME', '经营分析', tables, databases), '经营分析')
  assert.equal(resolveSubscriptionScopeLabel('TABLE', 'unknown', tables, databases), 'unknown')
})
