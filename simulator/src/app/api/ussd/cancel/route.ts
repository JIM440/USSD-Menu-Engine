export async function POST(request:Request){
 const headers={'Content-Type':'text/plain; charset=utf-8','Cache-Control':'no-store'};
 try{
  if(!request.headers.get('content-type')?.startsWith('application/x-www-form-urlencoded'))return new Response('Expected form data',{status:415,headers});
  const form=new URLSearchParams(await request.text());const fields=['sessionId','phoneNumber','serviceCode'];
  if(fields.some(k=>!form.get(k)||form.getAll(k).length!==1)||[...form.keys()].some(k=>!fields.includes(k)))return new Response('Invalid request',{status:400,headers});
  const upstream=await fetch(new URL('/api/ussd/cancel',process.env.USSD_BACKEND_URL||'http://localhost:8080'),{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:form,cache:'no-store',signal:AbortSignal.timeout(12000)});
  if(!upstream.ok)return new Response('Cancellation unavailable',{status:502,headers});
  const message=await upstream.text();
  if(!/^END(?:\s|$)/.test(message))return new Response('Invalid cancellation response',{status:502,headers});
  return new Response(message,{headers});
 }catch{return new Response('Cancellation unavailable',{status:502,headers})}
}
