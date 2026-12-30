/* Nén too/du-lieu/next-vi.txt thành src/main/assets/next-vi.bin. Chạy ở thư mục gốc.
   Thêm --check để chỉ kiểm hai tệp có khớp nhau không. Cách xếp dữ liệu: xem WordTable.kt. */
const fs=require('node:fs')
const src='too/du-lieu/next-vi.txt',dest='src/main/assets/next-vi.bin'
const rows=new Map()
for(const line of fs.readFileSync(src,'utf8').replace(/\r/g,'').split('\n')){
 if(!line)continue
 const [key,total,data]=line.split('\t')
 if(rows.has(key))throw Error('trùng hàng '+key)
 rows.set(key,[+total,data.split(' ').map(x=>{const i=x.lastIndexOf(':');return [x.slice(0,i),+x.slice(i+1)]})])
}
const plain=rows.get('')[1].map(x=>x[0].toLowerCase()),id=new Map(plain.map((w,i)=>[w,i]))
if(id.size!==plain.length)throw Error('từ gốc bị trùng')
// Dạng có chữ hoa xếp theo số lần xuất hiện để số nhỏ dành cho dạng hay dùng.
const cased=new Map()
for(const [,items] of rows.values())for(const [w] of items)if(!id.has(w))cased.set(w,(cased.get(w)||0)+1)
const upper=[...cased].sort((a,b)=>b[1]-a[1]||(a[0]<b[0]?-1:1)).map(x=>x[0])
const lows=upper.map(w=>{const i=id.get(w.toLowerCase());if(i===undefined)throw Error('thiếu '+w);return i})
upper.forEach((w,i)=>id.set(w,plain.length+i))
if(id.size>65535)throw Error('quá nhiều từ')
const varint=(out,v)=>{if(!Number.isInteger(v)||v<0||v>0x7fffffff)throw Error('số '+v);while(v>127){out.push(v%128+128);v=Math.floor(v/128)}out.push(v)}
const pack=([total,items])=>{
 const out=[];varint(out,total);varint(out,items.length)
 items.forEach(([w,n],i)=>{varint(out,id.get(w));varint(out,i?items[i-1][1]-n:n)})
 return Buffer.from(out)
}
const head=[],body=[]
varint(head,plain.length);varint(head,upper.length)
for(const w of [...plain,...upper]){const b=Buffer.from(w);varint(head,b.length);head.push(...b)}
for(const i of lows)varint(head,i)
const pairs=plain.map(()=>[])
for(const key of rows.keys()){
 const p=key.split(' ')
 if(p.length>2||key&&p.some(w=>!(id.get(w)<plain.length)))throw Error('khóa '+key)
 if(p.length===2)pairs[id.get(p[0])].push([id.get(p[1]),key])
}
varint(head,pairs.reduce((n,p)=>n+p.length,0))
const put=key=>{const b=pack(rows.get(key));body.push(b);varint(head,b.length)}
put('')
for(const w of plain)if(rows.has(w))put(w);else varint(head,0)
for(const list of pairs){
 list.sort((a,b)=>a[0]-b[0]);varint(head,list.length)
 let last=-1
 for(const [i,key] of list){varint(head,i-last-1);last=i;put(key)}
}
const out=Buffer.concat([Buffer.from('ZBT1'),Buffer.from(head),...body])
if(process.argv.includes('--check')){
 if(!fs.readFileSync(dest).equals(out))throw Error(dest+' không khớp '+src+', chạy node too/nen-bang.cjs')
}else fs.writeFileSync(dest,out)
console.log('next-vi.bin',rows.size,'hàng',id.size,'từ',out.length,'byte')
