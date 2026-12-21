import { BrowserRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Header, Footer, MobileBottomNav } from '@/components/Layout';
import { CartDrawer, ToastHost } from '@/components/CartDrawer';
import { HomePage } from '@/pages/HomePage';
import { ShopPage } from '@/pages/ShopPage';
import { ProductDetailPage } from '@/pages/ProductDetailPage';
import { DevModelsPage } from '@/pages/DevModelsPage';
import { CartPage } from '@/pages/CartPage';
import { CheckoutPage } from '@/pages/CheckoutPage';
import { LoginPage, RegisterPage, ResetPasswordPage } from '@/pages/AuthPages';
import { ProfilePage, AddressesPage, WishlistPage, OrdersPage, OrderDetailPage, TrackOrderPage } from '@/pages/AccountPages';
import { WholesalePage } from '@/pages/WholesalePage';
import { CollectionsPage, CollectionDetailPage, AboutPage, ContactPage, LegalPage } from '@/pages/InfoPages';
import { AdminPage } from '@/pages/AdminPage';

const queryClient = new QueryClient({
  defaultOptions: { queries: { refetchOnWindowFocus: false, retry: 1 } },
});

function AppShell() {
  const { pathname } = useLocation();
  const isAdmin = pathname.startsWith('/admin');

  return (
    <div className="min-h-screen flex flex-col bg-ivory text-charcoal">
      {!isAdmin && <Header />}
      <main className="flex-1">
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/shop" element={<ShopPage />} />
          <Route path="/category/:slug" element={<ShopPage />} />
          <Route path="/product/:slug" element={<ProductDetailPage />} />
          <Route path="/collections" element={<CollectionsPage />} />
          <Route path="/collections/:slug" element={<CollectionDetailPage />} />
          <Route path="/about" element={<AboutPage />} />
          <Route path="/contact" element={<ContactPage />} />
          <Route path="/wholesale" element={<WholesalePage />} />
          <Route path="/cart" element={<CartPage />} />
          <Route path="/checkout" element={<CheckoutPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/profile" element={<ProfilePage />} />
          <Route path="/addresses" element={<AddressesPage />} />
          <Route path="/wishlist" element={<WishlistPage />} />
          <Route path="/orders" element={<OrdersPage />} />
          <Route path="/orders/:orderNumber" element={<OrderDetailPage />} />
          <Route path="/track-order" element={<TrackOrderPage />} />
          <Route path="/dev/models" element={<DevModelsPage />} />
          <Route path="/admin/*" element={<AdminPage />} />
          <Route
            path="/privacy"
            element={<LegalPage title="Privacy Policy" sections={[
              { heading: 'Data We Collect', body: 'We collect contact, shipping, and account details solely to fulfill orders, provide GST invoices, and send transactional notifications.' },
              { heading: 'Payments & Security', body: 'Card and UPI credentials are handled directly by Razorpay when live keys are configured; PUNNYAI JEWELERS never stores card details.' },
            ]} />}
          />
          <Route
            path="/terms"
            element={<LegalPage title="Terms of Service" sections={[
              { heading: 'Silver Rate & Price Snapshots', body: 'Catalog prices dynamically reflect the configured 999 silver rate per gram. Placed orders retain an immutable price snapshot.' },
              { heading: 'Wholesale Accounts', body: 'Approved wholesale accounts must satisfy SKU minimum order quantities (MOQ) to retain trade pricing.' },
            ]} />}
          />
          <Route
            path="/shipping"
            element={<LegalPage title="Shipping Policy" sections={[
              { heading: 'Pan-India Dispatch', body: 'Orders are dispatched via Shiprocket partner couriers (SIMULATED when credentials are absent). Creating a shipment does not mark an order as shipped until dispatch.' },
            ]} />}
          />
          <Route
            path="/returns"
            element={<LegalPage title="Returns & Refunds" sections={[
              { heading: 'Inspection & Refunds', body: 'Returns and full/partial refunds follow our validated order state machine and provider confirmation. Late payments after stock reservation expiry are automatically flagged for refund review.' },
            ]} />}
          />
          <Route path="*" element={
            <div className="mx-auto max-w-xl px-4 py-24 text-center">
              <h1 className="font-display text-5xl text-emerald-deep">Page Not Found</h1>
              <a href="/" className="btn-emerald mt-6">Return Home</a>
            </div>
          } />
        </Routes>
      </main>
      {!isAdmin && <Footer />}
      {!isAdmin && <MobileBottomNav />}
      <CartDrawer />
      <ToastHost />
    </div>
  );
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <AppShell />
      </BrowserRouter>
    </QueryClientProvider>
  );
}
