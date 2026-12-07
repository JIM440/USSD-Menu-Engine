export async function GET(_request:Request,{params}:{params:Promise<{path?:string[]}>}){
 const {path=[]}=await params;
 if(path.length>2||(path[0]&&!/^[0-9a-f-]{36}$/i.test(path[0]))||(path[1]&&path[1]!=='purchases'))return Response.json({code:'NOT_FOUND',message:'Record not found.'},{status:404});
 try{
  const url=new URL('/api/demo/accounts'+(path.length?'/'+path.join('/'):''),process.env.USSD_BACKEND_URL||'http://localhost:8080');
  const response=await fetch(url,{cache:'no-store',signal:AbortSignal.timeout(12000)});
  return new Response(await response.text(),{status:response.status,headers:{'Content-Type':'application/json','Cache-Control':'no-store'}});
 }catch{return Response.json({code:'SERVICE_UNAVAILABLE',message:'Account service unavailable.'},{status:503})}
}
