function Sunrise({ large = false }: { large?: boolean }) {
  return (
    <div aria-hidden="true" className={`pointer-events-none absolute inset-x-0 bottom-0 ${large ? 'h-72 sm:h-96' : 'h-32 sm:h-52'}`}>
      <div
        className={`absolute rounded-full bg-peach ${
          large ? 'size-40 sm:size-56 right-[9%] bottom-28' : 'size-16 sm:size-30 right-[14%] bottom-14 sm:bottom-22'
        }`}
      />
      <svg viewBox="0 0 1280 420" preserveAspectRatio="none" className="absolute inset-0 size-full">
        <path className="fill-hill-1" d="M0 190C190 90 380 80 600 160S1010 270 1280 120V420H0z" />
        <path className="fill-hill-2" d="M0 290C240 190 420 230 660 270S1080 300 1280 210V420H0z" />
        <path className="fill-hill-3" d="M0 350C200 300 470 380 720 340S1120 300 1280 340V420H0z" />
        <path className="fill-plum" d="M0 396C300 350 520 410 800 388S1160 372 1280 392V420H0z" />
      </svg>
    </div>
  );
}

export default Sunrise;
