/* Run in the project root with Node. No network, no pretrained VietTelex frequency input.
   Derived tables under CC BY-SA 4.0. See assets/LICENSES-data.txt. */
const fs=require('node:fs'),crypto=require('node:crypto')
const inputs={}
function read(name,dir='src/main/assets/'){
 const s=fs.readFileSync(dir+name,'utf8').replace(/\r/g,'')
 inputs[name]=crypto.createHash('sha256').update(s).digest('hex')
 return s.trimEnd().split('\n')
}
function key(w){
 let s='',tone=''
 for(const c of w.normalize('NFD')){
   const t={'\u0301':'s','\u0300':'f','\u0309':'r','\u0303':'x','\u0323':'j'}[c]
   if(t)tone=t
   else if(c==='\u0302')s+=s.at(-1)
   else if(c==='\u0306'||c==='\u031b')s+='w'
   else s+=c==='đ'?'dd':c
 }
 return s+tone
}
const [root,...rest]=read('next-vi.txt','too/du-lieu/'),en=read('en-common.txt')
const split=s=>s.split(' ').map(p=>p.split(':'))
const freq=new Map(split(root.split('\t')[2]).map(([w,n])=>[w,+n]))
const vi=new Map(),common=new Set(),scores=new Map(),pairs=new Set()
for(const [w,n] of freq){
 const k=key(w)
 if(!/^[a-z]+$/.test(k))continue
 if(w!==k&&n>=(w.length<=3?90:12))common.add(k)
 if(!vi.has(k)||vi.get(k).n<n)vi.set(k,{w,n})
}
en.forEach((w,i)=>{
 if(!/^[a-z]{2,14}$/.test(w))return
 const e=Math.max(60,Math.round(248-14*Math.log(i+1)))
 const v=vi.get(w),n=v?Math.min(255,Math.round(15*Math.log(1+v.n))):0
 if(v||w.length>=3&&e>=150)scores.set(w,[e,n])
})
for(const row of rest){
 const [w,total,data]=row.split('\t')
 if(!data||w.includes(' '))continue
 const k=key(w),sc=scores.get(k)
 if(!sc||sc[0]-sc[1]<20||vi.get(k)?.w!==w)continue
 for(const [after,n] of split(data).slice(0,18)){
  const p=k+'>'+key(after)
  if(+n>=4&&+n/total>=.006&&p.length<=15&&/^[a-z]+>[a-z]+$/.test(p))pairs.add(p)
 }
}
const dest='src/main/java/viettelex/core/EnglishWordLists.kt'
let s=fs.readFileSync(dest,'utf8').replace(/\r/g,'')
function table(obj,name,values,count){
 const i=s.indexOf('internal object '+obj+' {'),j=s.indexOf('private const val '+name+' = """\n',i)
 const start=s.indexOf('\n',j)+1,end=s.indexOf('\n"""',start)
 if(i<0||j<0||end<0||!values.length)throw Error(name)
 const data=values.sort().join(' ').replace(/(.{1,95}) /g,'$1\n').trim()
 if(Buffer.byteLength(data)>64000)throw Error('table too large')
 s=s.slice(0,i)+s.slice(i,start).replace(new RegExp('const val '+count+' = [0-9]+'),'const val '+count+' = '+values.length)+data+s.slice(end)
}
table('CommonSyllables','DATA',[...common],'count')
table('EnglishFrequency','WORDS',[...scores.keys()].sort().map(w=>w+'='+(scores.get(w)[0]*256+scores.get(w)[1]).toString(16).padStart(4,'0')),'wordCount')
table('EnglishFrequency','PAIRS',[...pairs],'pairCount')
const record=JSON.stringify({inputs,common:common.size,words:scores.size,pairs:pairs.size},null,2)
console.log(record)
if(process.argv.includes('--check')){
 if(s!==fs.readFileSync(dest,'utf8').replace(/\r/g,'')||fs.readFileSync('too/tables.json','utf8').trim().replace(/\r/g,'')!==record)throw Error('tables differ')
}else{fs.writeFileSync(dest,s);fs.writeFileSync('too/tables.json',record+'\n')}
