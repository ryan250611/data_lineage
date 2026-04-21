import type { GraphEdge, GraphNode, GraphResponse } from '../services/api'

export type ColumnClickPayload = {
  tableId: string
  columnId?: string
}

export type TableCardColumn = {
  id: string
  columnName: string
  dataType: string
  severity: string
  status: string
  x: number
  y: number
}

export type PositionedTableCard = {
  id: string
  displayName: string
  tableName: string
  severity: string
  changed: boolean
  selected: boolean
  x: number
  y: number
  width: number
  height: number
  columns: TableCardColumn[]
}

export type Lane = {
  key: string
  label: string
  badgeX: number
  badgeY: number
  tableIds: string[]
}

export type ColumnLine = {
  id: string
  path: string
  color: string
  strokeWidth: number
}

export type ColumnModelLayout = {
  lanes: Lane[]
  tables: PositionedTableCard[]
  lines: ColumnLine[]
  surfaceSize: {
    width: number
    height: number
  }
}

type TableCard = {
  id: string
  displayName: string
  tableName: string
  severity: string
  changed: boolean
  selected: boolean
  columns: Array<Omit<TableCardColumn, 'x' | 'y'>>
}

const LANE_WIDTH = 320
const LANE_GAP = 36
const OUTER_PADDING_X = 32
const OUTER_PADDING_Y = 28
const LANE_BADGE_HEIGHT = 30
const LANE_BADGE_GAP = 14
const TABLE_CARD_GAP = 18
const TABLE_HEADER_HEIGHT = 72
const COLUMN_ROW_HEIGHT = 54
const TABLE_CONTENT_PADDING_BOTTOM = 8
const LINE_INSET_X = 18

export function buildColumnModelLayout(data: GraphResponse): ColumnModelLayout {
  const tableCards = buildTableCards(data.nodes)
  const lanesWithTables = buildLanes(data, tableCards)
  const positionedTables: PositionedTableCard[] = []
  const columnCenters = new Map<string, { x: number; y: number }>()
  const laneBadgeTop = OUTER_PADDING_Y
  let maxBottom = laneBadgeTop + LANE_BADGE_HEIGHT

  lanesWithTables.forEach((lane, laneIndex) => {
    const laneX = OUTER_PADDING_X + laneIndex * (LANE_WIDTH + LANE_GAP)
    let cursorY = laneBadgeTop + LANE_BADGE_HEIGHT + LANE_BADGE_GAP

    lane.tables.forEach((table) => {
      const columns = table.columns.map((column, columnIndex) => {
        const columnY = cursorY + TABLE_HEADER_HEIGHT + columnIndex * COLUMN_ROW_HEIGHT
        return {
          ...column,
          x: laneX,
          y: columnY
        }
      })

      const height =
        TABLE_HEADER_HEIGHT +
        columns.length * COLUMN_ROW_HEIGHT +
        TABLE_CONTENT_PADDING_BOTTOM

      positionedTables.push({
        ...table,
        x: laneX,
        y: cursorY,
        width: LANE_WIDTH,
        height,
        columns
      })

      columns.forEach((column) => {
        columnCenters.set(column.id, {
          x: laneX + LANE_WIDTH / 2,
          y: column.y + COLUMN_ROW_HEIGHT / 2
        })
      })

      cursorY += height + TABLE_CARD_GAP
      maxBottom = Math.max(maxBottom, cursorY)
    })
  })

  const lines = data.edges
    .map((edge) => createLine(edge, positionedTables, columnCenters))
    .filter((line): line is ColumnLine => Boolean(line))

  return {
    lanes: lanesWithTables.map((lane, laneIndex) => ({
      key: lane.key,
      label: lane.label,
      badgeX: OUTER_PADDING_X + laneIndex * (LANE_WIDTH + LANE_GAP),
      badgeY: laneBadgeTop,
      tableIds: lane.tables.map((table) => table.id)
    })),
    tables: positionedTables,
    lines,
    surfaceSize: {
      width:
        OUTER_PADDING_X * 2 +
        Math.max(0, lanesWithTables.length * LANE_WIDTH + Math.max(0, lanesWithTables.length - 1) * LANE_GAP),
      height: Math.max(720, maxBottom + OUTER_PADDING_Y)
    }
  }
}

function buildTableCards(nodes: GraphNode[]): TableCard[] {
  const map = new Map<string, TableCard>()

  nodes.forEach((node) => {
    const tableId = node.parentId || node.id
    const [tableName, columnName = node.label] = splitColumnLabel(node)
    const existing = map.get(tableId) || {
      id: tableId,
      displayName: node.details?.[0] || tableName,
      tableName,
      severity: node.severity,
      changed: node.changed,
      selected: node.selected,
      columns: []
    }

    existing.severity = highestSeverity(existing.severity, node.severity)
    existing.changed = existing.changed || node.changed
    existing.selected = existing.selected || node.selected
    existing.columns.push({
      id: node.id,
      columnName,
      dataType: node.subtitle,
      severity: node.severity,
      status: node.status || 'ACTIVE'
    })

    map.set(tableId, existing)
  })

  return Array.from(map.values()).map((table) => ({
    ...table,
    columns: table.columns.sort((left, right) => left.columnName.localeCompare(right.columnName, 'zh-CN'))
  }))
}

function buildLanes(data: GraphResponse, tables: TableCard[]) {
  const nodeMap = new Map(data.nodes.map((node) => [node.id, node]))
  const selected = tables.filter((table) => table.selected).map((table) => table.id)
  const anchorIds = selected.length ? selected : tables[0] ? [tables[0].id] : []
  const outgoing = new Map<string, Set<string>>()
  const incoming = new Map<string, Set<string>>()

  data.edges.forEach((edge) => {
    const sourceTable = nodeMap.get(edge.source)?.parentId
    const targetTable = nodeMap.get(edge.target)?.parentId
    if (!sourceTable || !targetTable || sourceTable === targetTable) return
    if (!outgoing.has(sourceTable)) outgoing.set(sourceTable, new Set<string>())
    if (!incoming.has(targetTable)) incoming.set(targetTable, new Set<string>())
    outgoing.get(sourceTable)?.add(targetTable)
    incoming.get(targetTable)?.add(sourceTable)
  })

  const levels = new Map<string, number>()
  anchorIds.forEach((id) => levels.set(id, 0))

  propagateLevels(anchorIds, outgoing, levels, 1)
  propagateLevels(anchorIds, incoming, levels, -1)

  let fallbackLevel = Math.max(0, ...Array.from(levels.values()))
  tables.forEach((table) => {
    if (!levels.has(table.id)) {
      fallbackLevel += 1
      levels.set(table.id, fallbackLevel)
    }
  })

  const minLevel = Math.min(...Array.from(levels.values()), 0)
  const grouped = new Map<number, TableCard[]>()
  tables.forEach((table) => {
    const normalizedLevel = (levels.get(table.id) || 0) - minLevel
    if (!grouped.has(normalizedLevel)) grouped.set(normalizedLevel, [])
    grouped.get(normalizedLevel)?.push(table)
  })

  return Array.from(grouped.entries())
    .sort((left, right) => left[0] - right[0])
    .map(([level, items]) => ({
      key: `lane-${level}`,
      label: laneLabel(level, anchorIds.length ? -minLevel : 0),
      tables: items.sort((left, right) =>
        right.selected === left.selected
          ? left.tableName.localeCompare(right.tableName, 'zh-CN')
          : Number(right.selected) - Number(left.selected)
      )
    }))
}

function propagateLevels(
  startIds: string[],
  adjacency: Map<string, Set<string>>,
  levels: Map<string, number>,
  direction: number
) {
  const queue = [...startIds]
  while (queue.length) {
    const current = queue.shift()
    if (!current) continue
    const currentLevel = levels.get(current) || 0
    adjacency.get(current)?.forEach((next) => {
      const candidate = currentLevel + direction
      const existing = levels.get(next)
      const shouldUpdate =
        existing === undefined ||
        (direction > 0 ? candidate < existing : candidate > existing)
      if (shouldUpdate) {
        levels.set(next, candidate)
        queue.push(next)
      }
    })
  }
}

function createLine(
  edge: GraphEdge,
  tables: PositionedTableCard[],
  columnCenters: Map<string, { x: number; y: number }>
) {
  const source = columnCenters.get(edge.source)
  const target = columnCenters.get(edge.target)
  if (!source || !target) return null

  const sourceTable = tables.find((table) => table.columns.some((column) => column.id === edge.source))
  const targetTable = tables.find((table) => table.columns.some((column) => column.id === edge.target))
  if (!sourceTable || !targetTable) return null

  const x1 = sourceTable.x + sourceTable.width - LINE_INSET_X
  const y1 = source.y
  const x2 = targetTable.x + LINE_INSET_X
  const y2 = target.y
  const curve = Math.max(52, Math.abs(x2 - x1) / 2)

  return {
    id: edge.id,
    color: edge.status === 'MANUAL' ? '#f59e0b' : '#2563eb',
    strokeWidth: edge.status === 'MANUAL' ? 2.8 : 2.2,
    path: `M ${x1} ${y1} C ${x1 + curve} ${y1}, ${x2 - curve} ${y2}, ${x2} ${y2}`
  }
}

function splitColumnLabel(node: GraphNode) {
  const lastIndex = node.label.lastIndexOf('.')
  if (lastIndex === -1) return [node.label, node.label]
  return [node.label.slice(0, lastIndex), node.label.slice(lastIndex + 1)]
}

function highestSeverity(left: string, right: string) {
  const rank: Record<string, number> = { P1: 3, P2: 2, P3: 1, NORMAL: 0 }
  return (rank[right] || 0) > (rank[left] || 0) ? right : left
}

export function laneLabel(level: number, centerLevel: number) {
  if (level === centerLevel) return '目标表'
  if (level < centerLevel) return `上游 ${centerLevel - level} 层`
  return `下游 ${level - centerLevel} 层`
}

export function severityClass(severity: string) {
  if (severity === 'P1') return 'is-p1'
  if (severity === 'P2') return 'is-p2'
  if (severity === 'P3') return 'is-p3'
  return 'is-normal'
}
