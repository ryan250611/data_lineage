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

test('buildColumnModelLayout creates visible lanes and column links for lineage graphs', async () => {
  const { buildColumnModelLayout } = await loadTsModule('./src/components/column-model-layout.ts')

  const graph = {
    nodes: [
      {
        id: 'col-ods-order-order-id',
        label: 'ods_order.order_id',
        type: 'column',
        severity: 'NORMAL',
        changed: false,
        selected: false,
        subtitle: 'varchar(64)',
        status: 'ACTIVE',
        parentId: 'tbl-ods-order',
        details: ['ODS 订单表']
      },
      {
        id: 'col-dwd-order-detail-order-id',
        label: 'dwd_order_detail.order_id',
        type: 'column',
        severity: 'NORMAL',
        changed: false,
        selected: true,
        subtitle: 'varchar(64)',
        status: 'ACTIVE',
        parentId: 'tbl-dwd-order-detail',
        details: ['DWD 订单明细']
      },
      {
        id: 'col-dwd-order-detail-amount',
        label: 'dwd_order_detail.amount',
        type: 'column',
        severity: 'P2',
        changed: true,
        selected: true,
        subtitle: 'decimal(20,4)',
        status: 'CHANGED',
        parentId: 'tbl-dwd-order-detail',
        details: ['DWD 订单明细']
      },
      {
        id: 'col-dws-sales-metric-gmv',
        label: 'dws_sales_metric.gmv',
        type: 'column',
        severity: 'P2',
        changed: true,
        selected: false,
        subtitle: 'decimal(20,4)',
        status: 'CHANGED',
        parentId: 'tbl-dws-sales-metric',
        details: ['销售指标宽表']
      }
    ],
    edges: [
      {
        id: 'cedge-1',
        source: 'col-ods-order-order-id',
        target: 'col-dwd-order-detail-order-id',
        label: '直接映射',
        type: 'auto',
        status: 'AUTO'
      },
      {
        id: 'cedge-2',
        source: 'col-dwd-order-detail-amount',
        target: 'col-dws-sales-metric-gmv',
        label: 'sum(amount)',
        type: 'auto',
        status: 'AUTO'
      }
    ]
  }

  const layout = buildColumnModelLayout(graph)

  assert.equal(layout.lanes.length, 3)
  assert.equal(layout.lanes[0].label, '上游 1 层')
  assert.equal(layout.lanes[1].label, '目标表')
  assert.equal(layout.lanes[2].label, '下游 1 层')
  assert.equal(layout.lines.length, 2)
  assert.ok(layout.surfaceSize.width > 0)
  assert.ok(layout.surfaceSize.height > 0)
})
