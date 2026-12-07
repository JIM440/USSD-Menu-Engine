"use client";
import {useRef,useState,useEffect} from 'react';
import {requestSession,cancelSession} from '../../lib/api/ussd';
import type {UssdResponse} from '../../types/ussd';
function CallIcon(){return <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M6.6 2.8 9 7.5c.3.6.2 1.2-.3 1.7l-1.5 1.5a17 17 0 0 0 6.1 6.1l1.5-1.5c.5-.5 1.1-.6 1.7-.3l4.7 2.4c.6.3.9.9.7 1.5-.4 2-1.9 3.2-4 3.1C10 21.5 2.5 14 2 6.1c-.1-2.1 1.1-3.6 3.1-4 .6-.2 1.2.1 1.5.7Z"/></svg>}
export function Phone({phoneNumber,available=true,onActiveChange,onOutcome}:{phoneNumber:string;available?:boolean;onActiveChange:(active:boolean)=>void;onOutcome:()=>void}){
 const [code,setCode]=useState('*123#'),[session,setSession]=useState<UssdResponse|null>(null),[input,setInput]=useState(''),[busy,setBusy]=useState(false),[error,setError]=useState('');
 const lock=useRef(false),call=useRef<HTMLButtonElement>(null),entry=useRef<HTMLInputElement>(null),dialog=useRef<HTMLElement>(null);
 const restoreFocus=useRef(false);
 const lastAction=useRef('start');
 const connection=useRef<{sessionId:string;phoneNumber:string;serviceCode:string;text:string}|null>(null);
 const ended=!!session?.message.match(/^END(?:\s|$)/);
 useEffect(()=>{if(busy)dialog.current?.focus();else if(error)dialog.current?.querySelector<HTMLButtonElement>('button')?.focus();else if(session&&!ended)entry.current?.focus()},[session,ended,busy,error]);
 useEffect(()=>{if(restoreFocus.current&&available&&!busy&&!session&&!error){call.current?.focus();restoreFocus.current=false}},[available,busy,session,error]);
 async function act(action:string){
  if(lock.current)return;
  lock.current=true;lastAction.current=action;setBusy(true);setError('');onActiveChange(true);
  if(!connection.current)connection.current={sessionId:crypto.randomUUID(),phoneNumber:phoneNumber,serviceCode:code,text:''};
  const payload={...connection.current,text:action==='start'?'':(connection.current.text?connection.current.text+'*':'')+input.trim()};
  try{
   if(action==='cancel'){
    const {sessionId,phoneNumber,serviceCode}=payload;
    await cancelSession({sessionId,phoneNumber,serviceCode});
    restoreFocus.current=true;connection.current=null;setSession(null);setInput('');onActiveChange(false);onOutcome();requestAnimationFrame(()=>call.current?.focus());
   }else{
    const data=await requestSession(payload);connection.current=payload;setSession(data);setInput('');
    if(/^END(?:\s|$)/.test(data.message)){onActiveChange(false);onOutcome()}
   }
  }
  catch(e){setError(e instanceof Error?e.message:'Connection failed. Please try again.')}
  finally{lock.current=false;setBusy(false)}
 }
 function close(){if(lock.current)return;if(connection.current&&!ended){void act('cancel');return}restoreFocus.current=true;connection.current=null;setSession(null);setInput('');setError('');onActiveChange(false);requestAnimationFrame(()=>call.current?.focus())}
 const body=session?.message.replace(/^(CON|END)(?:[ \t]|\r?\n)?/,'')??'';const lines=body.split('\n');const title=lines[0];
 return <><div className="phone"><i className="side left-one"/><i className="side left-two"/><i className="side right-one"/><div className="hardware"><i className="camera"/><i className="speaker"/></div><div className="screen"><div className="status"><span>10:24</span><div><svg viewBox="0 0 24 18" aria-label="Wi-Fi"><path d="M2 5Q12-3 22 5M5 9q7-6 14 0M9 13q3-3 6 0" fill="none" stroke="currentColor" strokeWidth="3"/><circle cx="12" cy="16" r="1.5"/></svg><i className="battery"/></div></div><div className="dialler"><h2>Telecom Services</h2><label className="sr-only" htmlFor="dial-code">USSD code</label><input id="dial-code" className="dial-code" value={code} onChange={e=>setCode(e.target.value)} maxLength={20} disabled={!!session||busy||!!error}/><div className="keypad">{['1','2','3','4','5','6','7','8','9','*','0','#'].map(key=><button key={key} disabled={!!session||busy||!!error} onClick={()=>setCode(c=>c.length<20?c+key:c)}>{key}</button>)}</div><button ref={call} className="call" aria-label="Start USSD session" disabled={busy||!!session||!!error||!code||!available} onClick={()=>act('start')}><CallIcon/></button></div><div className="navigation" aria-hidden="true"><span>◁</span><span>○</span><span>□</span></div>{(session||busy||error)&&<div className="scrim"><section ref={dialog} tabIndex={-1} role="dialog" aria-modal="true" aria-labelledby="menu-title" className="ussd-dialog" onKeyDown={e=>{if(e.key==='Escape'){e.preventDefault();void close()}if(e.key==='Tab'){const nodes=Array.from(e.currentTarget.querySelectorAll<HTMLElement>('input:not(:disabled), button:not(:disabled)'));if(!nodes.length){e.preventDefault();return}const first=nodes[0],last=nodes[nodes.length-1];if(e.shiftKey&&document.activeElement===first){e.preventDefault();last?.focus()}else if(!e.shiftKey&&document.activeElement===last){e.preventDefault();first?.focus()}}}}>{busy?<><h3 id="menu-title">USSD request</h3><div className="ussd-progress" role="status"><span className="ussd-spinner" aria-hidden="true"/>USSD code running…</div></>:error?<><h3 id="menu-title">Connection problem</h3><p role="alert" className="ussd-error">{error}</p><div className="actions"><button type="button" onClick={close}>Close</button><button className="send" type="button" onClick={()=>void act(lastAction.current)}>Retry</button></div></>:<><h3 id="menu-title">{title}</h3><div className="menu-text" aria-live="polite">{lines.slice(1).join('\n')}</div><form onSubmit={e=>{e.preventDefault();void act('respond')}}>{!ended&&<><label className="sr-only" htmlFor="option">Enter option</label><input ref={entry} id="option" className="option" placeholder="Enter option" autoComplete="off" inputMode="numeric" value={input} onChange={e=>setInput(e.target.value)} maxLength={100}/></>}<div className="actions"><button type="button" onClick={close} autoFocus={ended}>{ended?'Close':'Cancel'}</button>{!ended&&<button className="send" disabled={!input.trim()}>Send</button>}</div></form></>}</section></div>}</div></div></>;
}