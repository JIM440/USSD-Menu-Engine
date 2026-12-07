import http from 'k6/http';
import {check,sleep} from 'k6';
import {Rate} from 'k6/metrics';

const functionalErrors=new Rate('functional_errors');
export const options={
 vus:Number(__ENV.VUS||5),duration:__ENV.DURATION||'30s',
 thresholds:{http_req_duration:['p(95)<1000'],http_req_failed:['rate<0.01'],functional_errors:['rate<0.01']},
};
const base=__ENV.BASE_URL||'http://localhost:8080';
const phone=__ENV.PHONE_NUMBER||'+237671000001';
export default function(){
 const id=`load-${__VU}-${__ITER}-${Date.now()}`;
 const send=text=>http.post(base+'/api/ussd',{sessionId:id,phoneNumber:phone,serviceCode:'*123#',text});
 const start=send('');
 functionalErrors.add(!check(start,{'main menu':r=>r.status===200&&r.body.startsWith('CON')&&r.body.includes('Buy airtime')}));
 if(__ENV.WORKLOAD==='purchase'){
  for(const text of ['1','1*1','1*1*100']){
   const response=send(text);
   functionalErrors.add(!check(response,{'purchase menu':r=>r.status===200&&r.body.startsWith('CON')}));
  }
  const result=send('1*1*100*1');
  functionalErrors.add(!check(result,{'purchase outcome':r=>r.status===200&&r.body.startsWith('END')&&(r.body.includes('successful')||r.body.includes('Insufficient funds'))}));
  const retry=send('1*1*100*1');
  functionalErrors.add(!check(retry,{'identical confirmation retry':r=>r.status===200&&r.body===result.body}));
 }else{
  const end=send('2');
  functionalErrors.add(!check(end,{'balance result':r=>r.status===200&&r.body.startsWith('END')&&r.body.includes('Balance:')}));
 }
 sleep(0.1);
}
