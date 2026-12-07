import {test,expect} from '@playwright/test';
const origin=process.env.UI_BASE_URL||'http://localhost:3000';
test('live purchase updates account panel and cancellation reaches backend',async({page,request})=>{
 test.skip(process.env.RUN_LIVE_TESTS!=='1','Set RUN_LIVE_TESTS=1 with an isolated backend running.');
 test.setTimeout(90000);
 await expect.poll(async()=>(await request.get(origin+'/api/demo/accounts')).status(),{timeout:30000}).toBe(200);
 await page.goto(origin);
 await expect(page.getByRole('button',{name:'Start USSD session'})).toBeEnabled();
 const beforeText=await page.locator('.account-balance').innerText();
 const before=Number(beforeText.replace(/[^0-9]/g,''));
 expect(before).toBeGreaterThanOrEqual(100);
 await page.getByRole('button',{name:'Start USSD session'}).click();
 await expect(page.getByLabel('Demo caller')).toBeDisabled();
 for(const [input,next] of [['1','Buy airtime'],['1','Enter amount'],['100','Confirm simulated purchase'],['1','Simulated purchase successful']]){
  await page.getByLabel('Enter option').fill(input);
  await page.getByRole('button',{name:'Send',exact:true}).click();
  await expect(page.getByRole('dialog')).toContainText(next,{timeout:20000});
 }
 await expect(page.locator('.account-balance')).toContainText((before-100).toLocaleString('en-US'));
 await expect(page.locator('.latest-purchase')).toContainText('Successful');
 await page.screenshot({path:'../docs/screenshots/simulator/purchase-result.png',fullPage:true});
 await page.getByRole('button',{name:'Close',exact:true}).click();
 await page.getByRole('button',{name:'Start USSD session'}).click();
 await expect(page.getByRole('dialog')).toBeVisible();
 const cancelled=page.waitForResponse(r=>r.url().endsWith('/api/ussd/cancel')&&r.status()===200);
 await page.getByRole('button',{name:'Cancel',exact:true}).click();
 await cancelled;
 await expect(page.getByRole('dialog')).toHaveCount(0);
 await expect(page.getByLabel('Demo caller')).toBeEnabled();
});
test('live Exit, balance, purchase cancellation and return-home navigation',async({page,request})=>{
 test.skip(process.env.RUN_LIVE_TESTS!=='1','Live backend required.');
 test.setTimeout(90000);
 await expect.poll(async()=>(await request.get(origin+'/api/demo/accounts')).status(),{timeout:30000}).toBe(200);
 await page.goto(origin);
 const start=()=>page.getByRole('button',{name:'Start USSD session'}).click();
 const send=async(value:string,expected:string)=>{
  await page.getByLabel('Enter option').fill(value);
  await page.getByRole('button',{name:'Send',exact:true}).click();
  await expect(page.getByRole('dialog')).toContainText(expected,{timeout:20000});
 };
 const close=()=>page.getByRole('button',{name:'Close',exact:true}).click();
 await start();await send('0','Goodbye');await close();
 await start();await send('2','Balance:');await close();
 const balance=await page.locator('.account-balance').innerText();
 await start();await send('1','Buy airtime');await send('1','Enter amount');await send('100','Confirm simulated purchase');await send('2','Purchase cancelled');await close();
 await expect(page.locator('.account-balance')).toHaveText(balance);
 await start();await send('1','Buy airtime');await send('2','Enter recipient number');await send('bad','Invalid number');await send('00','Telecom Services');await send('0','Goodbye');await close();
 await expect(page.getByLabel('Demo caller')).toBeEnabled();
});
