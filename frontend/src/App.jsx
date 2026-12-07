import { Route, Routes } from 'react-router-dom';
import AppLayout from './components/layout/AppLayout';
import CartPage from './pages/CartPage';
import CheckoutPage from './pages/CheckoutPage';
import LoginPage from './pages/LoginPage';
import SignUpPage from './pages/SignUpPage';
import AccountPage from './pages/AccountPage';
import ManagerPage from './pages/ManagerPage';
import NotFoundPage from './pages/NotFoundPage';
import OrderHistoryPage from './pages/OrderHistoryPage';
import OrderConfirmationPage from './pages/OrderConfirmationPage';
import ShoppingOffersPage from './pages/ShoppingOffersPage';
import AddressForm from './components/address/AddressComponent';

function App() {
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route path="/" element={<ShoppingOffersPage />} />
        <Route path="/shop" element={<ShoppingOffersPage />} />
        <Route path="/cart" element={<CartPage />} />
        <Route path="/checkout" element={<CheckoutPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/sign-up" element={<SignUpPage />} />
        <Route path="/account" element={<AccountPage />} />
        <Route path="/order-history" element={<OrderHistoryPage />} />
        <Route path="/order-confirmation" element={<OrderConfirmationPage />} />
        <Route path="/manager" element={<ManagerPage />} />
        <Route path="/shop-offers" element={<ShoppingOffersPage />} />
        <Route path="/address" element={<AddressForm />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}

export default App;
