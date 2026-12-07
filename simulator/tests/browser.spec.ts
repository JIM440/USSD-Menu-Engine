import {test,expect} from '@playwright/test';
const origin=process.env.UI_BASE_URL||'http://localhost:3000';
test.beforeEach(async({page})=>{
 const account={id:'11111111-1111-4111-8111-111111111111',fullName:'Samuel Agbor',phoneNumber:'+237671000001',balanceXaf:10000,currency:'XAF'};
 const other={...account,id:'22222222-2222-4222-8222-222222222222',fullName:'Joy Etoa',phoneNumber:'+237671000002',balanceXaf:5000};
 await page.route('**/api/demo/accounts**',route=>{
  const path=new URL(route.request().url()).pathname;
  return route.fulfill({contentType:'application/json',body:JSON.stringify(path.endsWith('/purchases')?[]:path.endsWith('/accounts')?[account,other]:path.includes(other.id)?other:account)});
 });
 await page.route('**/api/ussd/cancel',route=>route.fulfill({contentType:'text/plain',body:'END Session cancelled.'}));
});
test('caller change refreshes balance and locks identity during the interaction',async({page})=>{
 let caller='';
 await page.route('**/api/ussd',route=>{
  caller=new URLSearchParams(route.request().postData()!).get('phoneNumber')!;
  return route.fulfill({contentType:'text/plain',body:'CON Telecom Services\n1. Buy airtime'});
 });
 await page.goto(origin);
 await expect(page.locator('.account-balance')).toContainText('10,000');
 await page.getByLabel('Demo caller').selectOption('22222222-2222-4222-8222-222222222222');
 await expect(page.locator('.account-balance')).toContainText('5,000');
 await page.getByRole('button',{name:'Start USSD session'}).click();
 await expect(page.getByRole('dialog')).toBeVisible();
 expect(caller).toBe('+237671000002');
 await expect(page.getByLabel('Demo caller')).toBeDisabled();
 await page.getByRole('button',{name:'Cancel',exact:true}).click();
 await expect(page.getByLabel('Demo caller')).toBeEnabled();
});
test('form contract, cumulative text, retries and close',async({page})=>{
 const requests:URLSearchParams[]=[];let fail=true;
 await page.route('**/api/ussd',async route=>{
  expect(route.request().headers()['content-type']).toBe('application/x-www-form-urlencoded');
  const form=new URLSearchParams(route.request().postData()!);requests.push(form);
  expect([...form.keys()].sort()).toEqual(['phoneNumber','serviceCode','sessionId','text']);
  const text=form.get('text');
  if(text==='1'&&fail){fail=false;await route.fulfill({status:502,body:'Unavailable'});return}
  await route.fulfill({contentType:'text/plain',body:text==='1*2'?'END Purchase complete\nSimulated receipt':'CON Telecom Services\nChoose an option'});
 });
 await page.setViewportSize({width:320,height:900});
 await page.goto(origin);
 await expect(page.locator('header')).toHaveCount(0);
 await expect(page.getByRole('heading',{name:'Telecom Services',exact:true})).toBeVisible();
 expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
 await page.getByRole('button',{name:'Start USSD session'}).click();
 await expect(page.getByLabel('Demo caller')).toBeDisabled();
 await page.getByLabel('Enter option').fill('1');
 await page.getByRole('button',{name:'Send',exact:true}).click();
 await expect(page.getByRole('dialog').getByRole('alert')).toContainText('Unable to connect');
 await expect(page.getByRole('dialog')).toContainText('Connection problem');
 await page.getByRole('button',{name:'Retry',exact:true}).click();
 await expect(page.getByLabel('Enter option')).toHaveValue('');
 await page.getByLabel('Enter option').fill('2');
 await page.getByRole('button',{name:'Send',exact:true}).click();
 await expect(page.getByRole('dialog')).toContainText('Purchase complete');
 expect(requests.map(r=>r.get('text'))).toEqual(['','1','1','1*2']);
 expect(new Set(requests.map(r=>r.get('sessionId'))).size).toBe(1);
 expect(requests[0].get('sessionId')).toBeTruthy();
 expect(requests[0].get('serviceCode')).toBe('*123#');
 await page.getByRole('button',{name:'Close',exact:true}).click();
 await expect(page.getByRole('dialog')).toHaveCount(0);
 await page.getByRole('button',{name:'Start USSD session'}).click();
 await expect(page.getByRole('dialog')).toBeVisible();
 expect(requests[4].get('sessionId')).not.toBe(requests[0].get('sessionId'));
 await page.getByRole('button',{name:'Cancel',exact:true}).click();
 await expect(page.getByRole('dialog')).toHaveCount(0);
 expect(requests).toHaveLength(5);
});
test('initial loading and errors remain inside the phone screen',async({page})=>{
 let release!:()=>void;
 const pending=new Promise<void>(resolve=>{release=resolve});
 await page.route('**/api/ussd',async route=>{
  await pending;
  await route.fulfill({status:502,body:'Unavailable'});
 });
 await page.goto(origin);
 await page.getByRole('button',{name:'Start USSD session'}).click();
 const screen=page.locator('.screen');
 await expect(screen.getByRole('dialog')).toContainText('USSD code running');
 await expect(screen.getByRole('status')).toBeVisible();
 release();
 await expect(screen.getByRole('dialog')).toContainText('Connection problem');
 await expect(screen.getByRole('alert')).toContainText('Unable to connect');
 await page.getByRole('button',{name:'Close',exact:true}).click();
 await expect(page.getByRole('dialog')).toHaveCount(0);
 await expect(page.getByRole('button',{name:'Start USSD session'})).toBeFocused();
});
