"use client";
import {useCallback,useEffect,useState} from 'react';
import {Phone} from './phone/Phone';
type Account={id:string;fullName:string;phoneNumber:string;balanceXaf:number;currency:string};
type Purchase={reference:string;recipientPhone:string;amountXaf:number;status:string;balanceAfterXaf:number;createdAt:string};
async function read<T>(path:string):Promise<T>{
 const response=await fetch(path,{cache:'no-store',signal:AbortSignal.timeout(15000)});
 if(!response.ok)throw new Error('Account information is unavailable. Please refresh.');
 return response.json();
}
export function Simulator(){
 const [accounts,setAccounts]=useState<Account[]>([]),[selected,setSelected]=useState(''),[account,setAccount]=useState<Account|null>(null),[purchase,setPurchase]=useState<Purchase|null>(null);
 const [active,setActive]=useState(false),[loading,setLoading]=useState(true),[error,setError]=useState('');
 const refresh=useCallback(async()=>{
  setLoading(true);setError('');
  try{
   const list=await read<Account[]>('/api/demo/accounts');setAccounts(list);
   const id=selected||list[0]?.id||'';
   if(!id){setAccount(null);setPurchase(null);setError('No active demo accounts are available.');return}
   const [details,history]=await Promise.all([read<Account>('/api/demo/accounts/'+id),read<Purchase[]>('/api/demo/accounts/'+id+'/purchases')]);
   setSelected(id);setAccount(details);setPurchase(history[0]||null);
  }catch(e){setError(e instanceof Error?e.message:'Unable to load account details.')}
  finally{setLoading(false)}
 },[selected]);
 useEffect(()=>{void refresh()},[refresh]);
 const changed=useCallback(()=>{void refresh()},[refresh]);
 return <div className="simulator-layout"><Phone key={selected} phoneNumber={account?.phoneNumber||''} available={!!account&&!loading&&!error} onActiveChange={setActive} onOutcome={changed}/><aside className="account-panel" aria-labelledby="account-title"><div className="panel-eyebrow">SIMULATOR ACCOUNT</div><h2 id="account-title">Your connection</h2><p className="panel-description">Choose a demo caller to explore the service. Caller selection is not authentication.</p><label htmlFor="caller">Demo caller</label><select id="caller" value={selected} onChange={e=>{setAccount(null);setPurchase(null);setSelected(e.target.value)}} disabled={active||loading}>{!accounts.length&&<option value="">{loading?'Loading accounts…':'No accounts available'}</option>}{accounts.map(a=><option key={a.id} value={a.id}>{a.fullName}</option>)}</select>{active&&<p className="panel-note">Caller locked while this interaction is active.</p>}{account&&<><dl className="account-details"><div><dt>Phone number</dt><dd>{account.phoneNumber}</dd></div><div><dt>Available balance</dt><dd className="account-balance">{account.balanceXaf.toLocaleString('en-US')} <span>{account.currency}</span></dd></div></dl><div className="latest-purchase"><h3>Latest purchase</h3>{purchase?<><span className={'purchase-status '+(purchase.status==='SUCCEEDED'?'success':'failed')}>{purchase.status==='SUCCEEDED'?'Successful':'Insufficient funds'}</span><p className="purchase-amount">{purchase.amountXaf.toLocaleString('en-US')} XAF</p><p>To {purchase.recipientPhone}</p><p className="purchase-reference">Reference: {purchase.reference}</p></>:<p>No purchases for this caller yet.</p>}</div></>}{error&&<p role="alert" className="panel-error">{error}</p>}<button className="refresh-account" onClick={()=>void refresh()} disabled={loading||active}>{loading?'Refreshing…':'Refresh account'}</button><p className="panel-note">Balances and purchases are simulated.</p></aside></div>
}
