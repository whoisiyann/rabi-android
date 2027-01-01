// Read catalog metadata from the migrated local Supabase stack. No application rows.
import { execFileSync } from 'node:child_process'
import { readFileSync, writeFileSync } from 'node:fs'
import { createHash } from 'node:crypto'
import assert from 'node:assert/strict'

const target = new URL('../supabase/RabiCheck_ERD_DB.vuerd.json', import.meta.url)
function query(sql) {
  const input = 'select coalesce(json_agg(r),\'[]\') from (' + sql + ') r;'
  return JSON.parse(execFileSync('docker', ['exec', '-i', 'supabase_db_Rabi', 'psql',
    '-XqAt', '-v', 'ON_ERROR_STOP=1', '-U', 'postgres', '-d', 'postgres'], { input, encoding: 'utf8' }))
}
const columns = query(`
  select n.nspname || '.' || t.relname as tbl, a.attname as name, a.attnum as num,
    format_type(a.atttypid,a.atttypmod) as type, a.attnotnull as required,
    a.attidentity <> '' as identity, pg_get_expr(d.adbin,d.adrelid) as def
  from pg_class t join pg_namespace n on n.oid=t.relnamespace
    join pg_attribute a on a.attrelid=t.oid
    left join pg_attrdef d on d.adrelid=t.oid and d.adnum=a.attnum
  where t.relkind='r' and a.attnum>0 and not a.attisdropped and
    (n.nspname in ('public','private') or (n.nspname='auth' and t.relname='users' and a.attname='id'))
  order by tbl,a.attnum`)
const indexes = query(`
  select n.nspname||'.'||t.relname as tbl, i.relname as name,
    x.indkey::smallint[] as cols,x.indoption::smallint[] as flags,x.indisprimary as pk,
    x.indisunique as uniq, pg_get_expr(x.indpred,x.indrelid) as predicate, pg_get_indexdef(i.oid) as ddl
  from pg_index x join pg_class t on t.oid=x.indrelid join pg_class i on i.oid=x.indexrelid
    join pg_namespace n on n.oid=t.relnamespace
  where n.nspname in ('public','private') or (n.nspname='auth' and t.relname='users' and x.indisprimary)
  order by tbl,name`)
const keys = query(`
  select c.conname as name, n.nspname||'.'||t.relname as child, m.nspname||'.'||p.relname as parent,
    c.conkey as childcols,c.confkey as parentcols,c.confdeltype as del,c.confupdtype as upd
  from pg_constraint c join pg_class t on t.oid=c.conrelid join pg_class p on p.oid=c.confrelid
    join pg_namespace n on n.oid=t.relnamespace join pg_namespace m on m.oid=p.relnamespace
  where c.contype='f' and n.nspname in ('public','private') order by child,name`)

// Arrange related records in columns with room for composite key connectors.
const position = {
  'private.provider_listings':[60,40], 'private.center_listings':[60,455],
  'public.towns':[620,85], 'private.clinics':[620,450],
  'private.activity_logs':[65,1310], 'private.vaccine_reports':[635,1330],
  'private.staff_accounts':[1200,40], 'auth.users':[1200,545],
  'private.daily_queues':[1200,920], 'private.referral_limits':[1200,1350],
  'private.queue_history':[1780,30], 'private.referrals':[1780,705],
  'private.referral_details':[2400,350], 'private.consent_notices':[2400,1350],
  'private.health_content':[3000,60], 'private.content_versions':[3000,520],
}
const erd = {
  $schema:'https://raw.githubusercontent.com/dineug/erd-editor/main/json-schema/schema.json',
  version:'3.0.0',
  settings:{originX:123.1312,originY:-118.8933,zoomLevel:1.16,show:417,database:16,databaseName:'RabiCheck',
    canvasType:'ERD',language:1,tableNameCase:8,columnNameCase:8,bracketType:1,
    relationshipDataTypeSync:false,columnOrder:[1,2,4,8,16,32,64],maxWidthComment:200,lockSettings:0},
  doc:{tableIds:[],relationshipIds:[],indexIds:[]},
  collections:{tableEntities:{},tableColumnEntities:{},relationshipEntities:{},indexEntities:{},indexColumnEntities:{}},
}
const {tableEntities,tableColumnEntities,relationshipEntities,indexEntities,indexColumnEntities} = erd.collections
const id = (...parts) => createHash('sha256').update(parts.join('/')).digest('hex').slice(0,25)
const ref = (tbl,num) => {
  const column = columns.find(c=>c.tbl===tbl && c.num===num)
  assert(column, 'Unmapped key in '+tbl)
  return id(tbl,column.name)
}
const unique = (tbl,cols) => indexes.some(k=>k.tbl===tbl && k.uniq && !k.predicate &&
  k.cols.length===cols.length && k.cols.every(n=>cols.includes(n)))
for (const col of columns) {
  const {tbl,name,num} = col
  const tableId = id(tbl)
  if (!tableEntities[tableId]) {
    assert(position[tbl], 'Add a diagram position for '+tbl)
    const [x,y] = position[tbl]
    erd.doc.tableIds.push(tableId)
    tableEntities[tableId] = {id:tableId,name:tbl,columnIds:[],ui:{x,y}}
    if (tbl==='auth.users') tableEntities[tableId].comment = 'Managed by Supabase Auth. Reference key only.'
  }
  const columnId = id(tbl,name)
  const pk = indexes.some(k=>k.tbl===tbl && k.pk && k.cols.includes(num))
  const options = (col.identity?1:0) | (pk?2:0) | (!pk && unique(tbl,[num])?4:0) | (col.required && !pk?8:0)
  tableColumnEntities[columnId] = {id:columnId,tableId,name,dataType:col.type,options}
  if (col.def) tableColumnEntities[columnId].default = col.def
  tableEntities[tableId].columnIds.push(columnId)
}
for (const k of indexes) {
  if (k.pk) continue
  const table = tableEntities[id(k.tbl)]
  // Vuerd has no predicate or expression slots. Preserve exact SQL in the table comment.
  if (k.predicate || k.cols.includes(0)) {
    table.comment = [table.comment,k.ddl].filter(Boolean).join('\n')
    continue
  }
  const indexId = id(k.tbl,'index',k.name)
  const indexColumnIds = k.cols.map((num,i)=>{
    const columnId = ref(k.tbl,num)
    const key = id(indexId,columnId)
    indexColumnEntities[key] = {id:key,indexId,columnId,orderType:k.flags[i]&1?2:1}
    return key
  })
  indexEntities[indexId] = {id:indexId,name:k.name,tableId:table.id,indexColumnIds,unique:k.uniq}
  erd.doc.indexIds.push(indexId)
}
const actions = {a:2,c:4,n:8,d:16,r:32}
for (const k of keys) {
  const key = id(k.child,'fk',k.name)
  const end = (tbl,cols) => ({tableId:id(tbl),columnIds:cols.map(n=>ref(tbl,n))})
  relationshipEntities[key] = {id:key,relationshipType:unique(k.child,k.childcols)?2:4,
    onDelete:actions[k.del],onUpdate:actions[k.upd],start:end(k.parent,k.parentcols),end:end(k.child,k.childcols)}
  erd.doc.relationshipIds.push(key)
}
assert.equal(Object.keys(tableColumnEntities).length,columns.length)
assert.equal(Object.keys(relationshipEntities).length,keys.length)
assert.equal(erd.doc.tableIds.length,Object.keys(position).length)
if (process.argv.includes('--check')) assert.deepEqual(JSON.parse(readFileSync(target,'utf8')),erd)
else writeFileSync(target,JSON.stringify(erd,null,2)+'\n')
console.log(erd.doc.tableIds.length,'entities,',columns.length,'fields,',keys.length,'foreign keys')
