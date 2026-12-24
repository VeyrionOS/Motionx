import { useState } from 'react';
import { ArrowUpRight, Download, ExternalLink } from 'lucide-react';

const REPO_URL = 'https://github.com/VeyrionOS/Motionx-apk';
const RELEASES_URL = 'https://github.com/VeyrionOS/Motionx-apk/releases';
const LATEST_RELEASE_URL = 'https://github.com/VeyrionOS/Motionx-apk/releases/latest';

const APK_SPECS = [
  { label: 'Versión', value: '0.0.4-beta', mono: true },
  { label: 'Sistema operativo', value: 'Android 10 (API 29) o superior', mono: false },
  { label: 'Arquitectura', value: 'arm64-v8a (64 bits)', mono: true },
  { label: 'Distribución', value: 'APK directo desde GitHub', mono: false },
  { label: 'Repositorio', value: 'github.com/VeyrionOS/Motionx-apk', mono: true, href: REPO_URL },
];

const INSTALL_STEPS = [
  {
    number: '01.',
    title: 'Descarga el archivo APK',
    description:
      'Accede al repositorio oficial en GitHub y descarga la última versión publicada de Motionx para Android.',
  },
  {
    number: '02.',
    title: 'Autoriza la instalación',
    description:
      'Si tu dispositivo muestra un aviso de seguridad, habilita la instalación desde el navegador o gestor de archivos.',
  },
  {
    number: '03.',
    title: 'Instala y abre Motionx',
    description:
      'Pulsa sobre el APK descargado, confirma la instalación y abre la aplicación desde tu pantalla de inicio.',
  },
];

function MotionxIcon({ className = 'w-14 h-14 rounded-[16px]' }: { className?: string }) {
  const [failed, setFailed] = useState(false);

  if (failed) {
    return (
      <div
        className={`${className} flex items-center justify-center bg-gradient-to-br from-[#1B1F29] to-[#0D0F14] border border-white/15 shrink-0`}
        aria-label="Motionx"
      >
        <svg viewBox="0 0 32 32" className="w-3/5 h-3/5" aria-hidden="true">
          <path d="M5 24V8h4.5L16 18.2 22.5 8H27v16h-4V14.8L17.4 23h-2.8L9 14.8V24H5Z" fill="#F4F6FA" />
          <path d="M19.5 16.5L26 20.5 19.5 24.5V16.5Z" fill="#FF5436" />
        </svg>
      </div>
    );
  }

  return (
    <div className={`${className} overflow-hidden border border-white/15 bg-[#0B0D12] shrink-0`}>
      <img
        src="/images/motionx-icon.jpg"
        alt="Icono de Motionx"
        referrerPolicy="no-referrer"
        onError={() => setFailed(true)}
        className="w-full h-full object-cover"
      />
    </div>
  );
}

export function App() {
  const [heroFailed, setHeroFailed] = useState(false);

  return (
    <div className="min-h-screen bg-[#08090C] text-[#F4F6FA] flex flex-col">
      {/* Top Bar */}
      <header className="sticky top-0 z-30 bg-[#08090C]/90 backdrop-blur-md border-b border-[#232834]/80">
        <div className="max-w-5xl mx-auto px-6 h-16 flex items-center justify-between gap-8">
          <a
            href="#descarga"
            className="text-lg font-bold tracking-[-0.03em] text-[#F4F6FA] whitespace-nowrap shrink-0 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#FF5436] rounded-sm"
          >
            Motionx
          </a>

          <nav className="hidden sm:flex items-center gap-6 text-sm font-medium text-[#949CAE]">
            <a
              href="#descarga"
              className="hover:text-[#F4F6FA] transition-colors whitespace-nowrap shrink-0"
            >
              Descarga
            </a>
            <a
              href="#requisitos"
              className="hover:text-[#F4F6FA] transition-colors whitespace-nowrap shrink-0"
            >
              Requisitos
            </a>
            <a
              href="#instalacion"
              className="hover:text-[#F4F6FA] transition-colors whitespace-nowrap shrink-0"
            >
              Instalación
            </a>
          </nav>

          <a
            href={LATEST_RELEASE_URL}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold text-white bg-[#FF5436] hover:bg-[#FF6A4E] rounded-lg transition-colors whitespace-nowrap shrink-0 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 focus-visible:ring-offset-[#08090C] focus-visible:ring-[#FF5436]"
          >
            <Download className="w-3.5 h-3.5" aria-hidden="true" />
            Descargar APK
          </a>
        </div>
      </header>

      <main className="flex-1">
        {/* Hero */}
        <section id="descarga" className="max-w-5xl mx-auto px-6 pt-16 pb-20 lg:pt-24 lg:pb-24">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-10 lg:gap-12 items-stretch">
            <div className="lg:col-span-7 flex flex-col justify-center">
              <MotionxIcon className="w-16 h-16 rounded-[18px] mb-8 shadow-[0_14px_40px_rgba(0,0,0,0.55)]" />

              <h1
                className="text-[clamp(2.25rem,4.5vw,3.5rem)] font-bold tracking-[-0.035em] leading-[1.08] text-[#F4F6FA]"
                style={{ textWrap: 'balance' }}
              >
                Descarga Motionx para Android
              </h1>

              <p className="mt-5 text-[16px] leading-[1.65] text-[#949CAE] max-w-[52ch]">
                Obtén el archivo APK oficial de Motionx directamente desde GitHub e instálalo en
                tu teléfono Android.
              </p>

              <div className="mt-6 flex flex-wrap items-center gap-x-2.5 gap-y-1 text-[13px] text-[#949CAE] tabular-nums">
                <span className="font-mono text-[#F4F6FA]">v0.0.4-beta</span>
                <span aria-hidden="true">·</span>
                <span>Android 10+</span>
                <span aria-hidden="true">·</span>
                <span className="font-mono">arm64-v8a</span>
              </div>

              <div className="mt-9 flex flex-wrap items-center gap-5">
                <a
                  href={LATEST_RELEASE_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center justify-center gap-2.5 px-6 py-3.5 min-h-[48px] text-sm font-semibold text-white bg-[#FF5436] hover:bg-[#FF6A4E] active:scale-[0.99] rounded-xl transition-all whitespace-nowrap shrink-0 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 focus-visible:ring-offset-[#08090C] focus-visible:ring-[#FF5436]"
                >
                  <Download className="w-4 h-4" aria-hidden="true" />
                  Descargar APK en GitHub
                </a>

                <a
                  href={REPO_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 py-2 text-sm font-medium text-[#949CAE] hover:text-[#F4F6FA] transition-colors whitespace-nowrap shrink-0"
                >
                  Ver repositorio
                  <ArrowUpRight className="w-4 h-4" aria-hidden="true" />
                </a>
              </div>
            </div>

            <div className="lg:col-span-5 flex">
              <div className="relative w-full min-h-[280px] lg:min-h-[380px] rounded-2xl overflow-hidden border border-[#232834] bg-[#11141B]">
                {!heroFailed ? (
                  <img
                    src="/images/hero-cinema.jpg"
                    alt="Vista visual de Motionx"
                    referrerPolicy="no-referrer"
                    onError={() => setHeroFailed(true)}
                    className="w-full h-full object-cover"
                  />
                ) : (
                  <div className="w-full h-full bg-gradient-to-br from-[#1B1F29] via-[#11141B] to-[#08090C]" />
                )}
                <div
                  className="absolute inset-0 bg-gradient-to-t from-[#08090C]/90 via-[#08090C]/35 to-transparent"
                  aria-hidden="true"
                />
                <div className="absolute inset-x-0 bottom-0 p-6 flex items-end justify-between gap-4">
                  <div>
                    <p className="text-[13px] text-[#949CAE]">Archivo oficial</p>
                    <p className="mt-0.5 text-lg font-semibold tracking-[-0.02em] text-[#F4F6FA]">
                      VeyrionOS / Motionx-apk
                    </p>
                  </div>
                  <a
                    href={RELEASES_URL}
                    target="_blank"
                    rel="noopener noreferrer"
                    aria-label="Abrir releases en GitHub"
                    className="w-10 h-10 rounded-full bg-[#14171F]/90 border border-white/15 flex items-center justify-center text-[#F4F6FA] hover:bg-[#FF5436] hover:border-[#FF5436] transition-colors shrink-0"
                  >
                    <ExternalLink className="w-4 h-4" aria-hidden="true" />
                  </a>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Requisitos / Información del APK */}
        <section id="requisitos" className="max-w-5xl mx-auto px-6 py-16 border-t border-[#232834]">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12">
            <div className="lg:col-span-4">
              <h2 className="text-2xl font-semibold tracking-[-0.025em] text-[#F4F6FA]">
                Información del APK
              </h2>
              <p className="mt-3 text-[15px] leading-[1.6] text-[#949CAE]">
                Detalles técnicos de la compilación de Android disponible en el repositorio.
              </p>
            </div>

            <div className="lg:col-span-8">
              <dl className="divide-y divide-[#232834] border-y border-[#232834]">
                {APK_SPECS.map((spec) => (
                  <div
                    key={spec.label}
                    className="py-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-1.5"
                  >
                    <dt className="text-sm text-[#949CAE]">{spec.label}</dt>
                    <dd
                      className={`text-sm font-medium text-[#F4F6FA] tabular-nums ${
                        spec.mono ? 'font-mono text-[13px]' : ''
                      }`}
                    >
                      {spec.href ? (
                        <a
                          href={spec.href}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex items-center gap-1 hover:text-[#FF5436] transition-colors"
                        >
                          {spec.value}
                          <ArrowUpRight className="w-3.5 h-3.5" aria-hidden="true" />
                        </a>
                      ) : (
                        spec.value
                      )}
                    </dd>
                  </div>
                ))}
              </dl>
            </div>
          </div>
        </section>

        {/* Instalación */}
        <section id="instalacion" className="max-w-5xl mx-auto px-6 py-16 border-t border-[#232834]">
          <div className="max-w-xl">
            <h2 className="text-2xl font-semibold tracking-[-0.025em] text-[#F4F6FA]">
              Cómo instalar
            </h2>
            <p className="mt-3 text-[15px] leading-[1.6] text-[#949CAE]">
              Tres pasos sencillos para tener Motionx listo en tu dispositivo Android.
            </p>
          </div>

          <div className="mt-10 grid grid-cols-1 md:grid-cols-3 gap-8">
            {INSTALL_STEPS.map((step) => (
              <div key={step.number} className="pt-5 border-t border-[#232834]">
                <p className="font-mono text-[13px] font-medium text-[#FF5436] tabular-nums">
                  {step.number}
                </p>
                <h3 className="mt-3 text-base font-semibold tracking-[-0.015em] text-[#F4F6FA]">
                  {step.title}
                </h3>
                <p className="mt-2 text-sm leading-[1.6] text-[#949CAE]">{step.description}</p>
              </div>
            ))}
          </div>

          <div className="mt-12 pt-8 border-t border-[#232834] flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <p className="text-sm text-[#949CAE]">
              Todas las versiones y archivos descargables se publican en GitHub.
            </p>
            <a
              href={REPO_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex items-center justify-center gap-2 px-5 py-2.5 text-sm font-semibold text-[#F4F6FA] bg-[#14171F] hover:bg-[#1B1F29] border border-[#232834] rounded-xl transition-colors whitespace-nowrap shrink-0"
            >
              Ir a GitHub
              <ArrowUpRight className="w-4 h-4" aria-hidden="true" />
            </a>
          </div>
        </section>
      </main>

      {/* Footer */}
      <footer className="border-t border-[#232834]">
        <div className="max-w-5xl mx-auto px-6 py-8 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <MotionxIcon className="w-7 h-7 rounded-[8px]" />
            <span className="text-sm font-semibold tracking-[-0.02em] text-[#F4F6FA]">Motionx</span>
            <span className="text-xs text-[#949CAE]" aria-hidden="true">·</span>
            <span className="text-xs text-[#949CAE]">Veyrion</span>
          </div>

          <div className="flex items-center gap-6 text-xs text-[#949CAE]">
            <a
              href={LATEST_RELEASE_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="hover:text-[#F4F6FA] transition-colors whitespace-nowrap"
            >
              Última versión
            </a>
            <a
              href={RELEASES_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="hover:text-[#F4F6FA] transition-colors whitespace-nowrap"
            >
              Releases
            </a>
            <a
              href={REPO_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="hover:text-[#F4F6FA] transition-colors whitespace-nowrap"
            >
              VeyrionOS/Motionx-apk
            </a>
          </div>
        </div>
      </footer>
    </div>
  );
}

export default App;
