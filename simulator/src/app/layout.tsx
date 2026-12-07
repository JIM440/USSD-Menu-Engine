import type { Metadata } from 'next';
import './globals.css';
export const metadata: Metadata = {title:'USSD Menu Machine',description:'Test a USSD session.'};
export default function Layout({children}:{children:React.ReactNode}) {return <html lang="en"><body>{children}</body></html>}
