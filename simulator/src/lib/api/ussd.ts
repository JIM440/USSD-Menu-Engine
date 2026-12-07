import type { UssdRequest,UssdResponse } from '../../types/ussd';
export async function requestSession(payload:UssdRequest):Promise<UssdResponse>{
 const response=await fetch('/api/ussd',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded','Accept':'text/plain'},body:new URLSearchParams(payload),signal:AbortSignal.timeout(15000)});
 if(!response.ok)throw new Error('Unable to connect. Please try again. No purchase has been confirmed.');
 const message=await response.text();
 if(!/^(CON|END)(?:\s|$)/.test(message))throw new Error('The server returned an invalid response. Please try again.');
 return {sessionId:payload.sessionId,message};
}
export async function cancelSession(payload:Pick<UssdRequest,'sessionId'|'phoneNumber'|'serviceCode'>):Promise<UssdResponse>{
 const response=await fetch('/api/ussd/cancel',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams(payload),signal:AbortSignal.timeout(15000)});
 if(!response.ok)throw new Error('Unable to cancel the session. Retry cancellation or wait for the session to expire.');
 const message=await response.text();
 if(!/^END(?:\s|$)/.test(message))throw new Error('Invalid cancellation response. Please retry.');
 return {sessionId:payload.sessionId,message};
}
