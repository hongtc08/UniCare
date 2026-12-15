/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      fontFamily: {
        sans: ['Inter', '-apple-system', 'BlinkMacSystemFont', 'Segoe UI', 'Roboto', 'sans-serif'],
      },
      colors: {
        canvas: '#E9EEF5',
        surface: '#FFFFFF',
        hairline: '#E2E8F0',
        brand: {
          50: '#EFF4FF',
          100: '#DBEAFE',
          200: '#BFDBFE',
          600: '#2563EB',
          700: '#1D4ED8',
          900: '#0F172A',
        },
      },
      boxShadow: {
        card: '0 4px 16px -4px rgba(30, 41, 59, 0.08)',
        cta: '0 6px 16px -4px rgba(37, 99, 235, 0.28)',
      },
    },
  },
  plugins: [],
}