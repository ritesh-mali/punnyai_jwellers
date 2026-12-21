export type Lang = 'en' | 'hi' | 'mr';

const en = {
  brand: 'PUNNYAI JEWELERS',
  tagline: 'Crafted in Silver. Made for Generations.',
  nav: {
    home: 'Home',
    shop: 'Shop',
    collections: 'Collections',
    wholesale: 'Wholesale',
    about: 'About',
    contact: 'Contact',
    track: 'Track Order',
    models: '3D Models',
    admin: 'Admin',
  },
  hero: {
    eyebrow: 'Fine Silver Jewellery • Retail & Wholesale India',
    headline: 'Crafted in Silver. Made for Generations.',
    subtitle: 'Explicit purity, live silver-rate pricing, and timeless Indian craftsmanship shaped for heirloom beauty and wholesale partnerships.',
    ctaPrimary: 'Shop Collection',
    ctaSecondary: 'Wholesale Enquiry',
  },
  sections: {
    categories: 'Shop by Category',
    featured: 'Featured Creations',
    bestsellers: 'Bestsellers',
    newArrivals: 'New Arrivals',
    whyUs: 'Why PUNNYAI JEWELERS',
    purityGuide: 'Purity & Transparency Guide',
    craftsmanship: 'Artisanal Craftsmanship',
    wholesaleTitle: 'Partner With Us for Wholesale Across India',
    testimonials: 'Client Voices',
    social: 'From Our Atelier',
    newsletter: 'Join the Private Silver Circle',
  },
  product: {
    illustrativeNotice: 'Illustrative 3D model, not the actual product',
    addToCart: 'Add to Cart',
    outOfStock: 'Out of Stock',
    wishlist: 'Wishlist',
    priceBreakdown: 'Transparent Price Breakdown',
  },
};

export const translations: Record<Lang, typeof en> = {
  en,
  // Placeholder namespaces structured for future Marathi & Hindi localization
  hi: en,
  mr: en,
};

export function useT(lang: Lang = 'en') {
  return translations[lang] || translations.en;
}
