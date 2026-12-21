/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        emerald: {
          deep: '#0E3B34',
          dark: '#081F1C',
          soft: '#144F46',
          muted: '#1E5B52',
        },
        ivory: {
          DEFAULT: '#FAF6EE',
          warm: '#F3ECE0',
        },
        gold: {
          DEFAULT: '#C9A45C',
          light: '#DFC080',
          dark: '#9E7C3B',
        },
        maroon: {
          DEFAULT: '#6E1F35',
          dark: '#521426',
          light: '#8E2E49',
        },
        silver: {
          DEFAULT: '#D9DCE1',
          bright: '#F0F2F5',
          muted: '#9AA1AC',
        },
        charcoal: {
          DEFAULT: '#1E1E1E',
          soft: '#4A4A4A',
          muted: '#6B6B6B',
        },
      },
      fontFamily: {
        display: ['"Cormorant Garamond"', 'Georgia', 'serif'],
        sans: ['Manrope', 'system-ui', '-apple-system', 'sans-serif'],
      },
      boxShadow: {
        luxury: '0 20px 50px -20px rgba(8, 31, 28, 0.22)',
        card: '0 10px 30px -15px rgba(8, 31, 28, 0.12)',
        goldGlow: '0 0 32px rgba(201, 164, 92, 0.25)',
      },
      backgroundImage: {
        'emerald-hero': 'radial-gradient(circle at 68% 42%, #155349 0%, #0E3B34 42%, #081F1C 100%)',
        'gold-line': 'linear-gradient(90deg, transparent 0%, #C9A45C 50%, transparent 100%)',
      },
    },
  },
  plugins: [],
};
