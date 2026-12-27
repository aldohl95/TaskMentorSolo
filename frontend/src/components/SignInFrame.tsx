import type { ReactNode } from 'react';
import HelpLink from './HelpLink';
import Sunrise from './Sunrise';

function SignInFrame({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="relative overflow-hidden min-h-screen flex flex-col items-center gap-7 bg-linear-to-b from-dawn to-sand px-4 pt-12 sm:pt-16 pb-56 sm:pb-72">
      <Sunrise large />
      <p className="relative text-3xl font-extrabold tracking-tight">TaskMentor</p>
      <main className="relative w-full max-w-md bg-white rounded-[1.75rem] p-6 sm:p-9 space-y-5 shadow-[0_18px_50px_rgb(90_30_74/0.15)]">
        <h1 className="text-[2rem] leading-tight font-extrabold tracking-tight">{title}</h1>
        {children}
      </main>
      <p className="relative"><HelpLink /></p>
    </div>
  );
}

export default SignInFrame;
