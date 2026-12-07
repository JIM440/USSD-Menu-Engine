export const runtime='nodejs';
const fields=['sessionId','phoneNumber','serviceCode','text'];
export async function POST(request:Request){
 const headers={'Content-Type':'text/plain; charset=utf-8','Cache-Control':'no-store'};
 try{
  if(!request.headers.get('content-type')?.startsWith('application/x-www-form-urlencoded'))return new Response('Expected form-encoded request',{status:415,headers});
  const form=new URLSearchParams(await request.text());
  if(fields.some(key=>!form.has(key)||form.getAll(key).length!==1)||Array.from(form.keys()).some(key=>!fields.includes(key))||fields.slice(0,3).some(key=>!form.get(key))||Array.from(form.values()).some(value=>value.length>4096))return new Response('Invalid request',{status:400,headers});
  const url=new URL('/api/ussd',process.env.USSD_BACKEND_URL||'http://localhost:8080');
  const upstream=await fetch(url,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded','Accept':'text/plain'},body:form,signal:AbortSignal.timeout(12000),cache:'no-store'});
  if(!upstream.ok)return new Response('Backend unavailable',{status:502,headers});
  const message=await upstream.text();
  if(!/^(CON|END)(?:\s|$)/.test(message))return new Response('Invalid backend response',{status:502,headers});
  return new Response(message,{headers});
 }catch{return new Response('Unable to connect to the USSD backend',{status:502,headers})}
}
