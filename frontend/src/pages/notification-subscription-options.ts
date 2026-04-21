import type { SourceDatabase, TableMetadata } from '../services/api'

export type SubscriptionScopeType = 'TABLE' | 'DATABASE' | 'THEME'

export type SubscriptionScopeOption = {
  value: string
  label: string
  description?: string
}

export function buildSubscriptionScopeOptions(
  scopeType: SubscriptionScopeType,
  tables: Array<Pick<TableMetadata, 'id' | 'displayName' | 'schemaName' | 'tableName' | 'theme'>>,
  databases: Array<Pick<SourceDatabase, 'id' | 'name'>>
): SubscriptionScopeOption[] {
  if (scopeType === 'TABLE') {
    return [...tables]
      .sort((left, right) => left.displayName.localeCompare(right.displayName, 'zh-CN'))
      .map((table) => ({
        value: table.id,
        label: table.displayName,
        description: `${table.schemaName}.${table.tableName}`
      }))
  }

  if (scopeType === 'DATABASE') {
    return [...databases]
      .sort((left, right) => left.name.localeCompare(right.name, 'zh-CN'))
      .map((database) => ({
        value: database.id,
        label: database.name
      }))
  }

  const themeSet = new Set(
    tables
      .map((table) => table.theme?.trim())
      .filter((theme): theme is string => Boolean(theme))
  )

  return Array.from(themeSet)
    .sort((left, right) => left.localeCompare(right, 'zh-CN'))
    .map((theme) => ({
      value: theme,
      label: theme
    }))
}

export function resolveSubscriptionScopeLabel(
  scopeType: SubscriptionScopeType,
  scopeId: string,
  tables: Array<Pick<TableMetadata, 'id' | 'displayName' | 'theme'>>,
  databases: Array<Pick<SourceDatabase, 'id' | 'name'>>
) {
  if (scopeType === 'TABLE') {
    return tables.find((table) => table.id === scopeId)?.displayName || scopeId
  }

  if (scopeType === 'DATABASE') {
    return databases.find((database) => database.id === scopeId)?.name || scopeId
  }

  if (scopeType === 'THEME') {
    return tables.some((table) => table.theme === scopeId) ? scopeId : scopeId
  }

  return scopeId
}
