import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import CartSidebar from '../components/cart/CartSidebar';
import Header from '../components/layout/Header';
import { formatMoney } from '../components/orders/DeliveryStatus';
import { API_TOKEN_KEY } from '../services/apiClient';
import { getCurrentUser } from '../services/customerService';
import { cancelCheckout, checkoutCart, getCart } from '../services/orderService';

function splitAddress(value = '') {
  // the city is the part right before the state, so "123 Main St, Apt 4, San Jose, CA 95112" keeps the apartment in the street
  const match = value
    .replace(/\s*,?\s*\n\s*/g, ', ')
    .match(/^\s*(.+?)\s*,\s*([^,]+?)\s*,\s*([A-Za-z]{2})[\s,]+(\d{5}(?:-\d{4})?)\s*$/);
  return match
    ? { street: match[1], city: match[2], state: match[3], zip: match[4] }
    : { street: value, city: '', state: '', zip: '' };
}

function CheckoutPage() {
  const isLoggedIn = Boolean(localStorage.getItem(API_TOKEN_KEY));
  const [searchParams, setSearchParams] = useSearchParams();
  const [cart, setCart] = useState(null);
  const [street, setStreet] = useState('');
  const [city, setCity] = useState('');
  const [state, setState] = useState('');
  const [zip, setZip] = useState('');
  const [isLoading, setIsLoading] = useState(isLoggedIn);
  const [isPaying, setIsPaying] = useState(false);
  const [error, setError] = useState('');
  const [addressError, setAddressError] = useState(false);
  const [notice, setNotice] = useState('');

  useEffect(() => {
    if (!isLoggedIn) return undefined;
    let isCurrent = true;

    async function load() {
      // Back from Stripe without paying: release the held items first so the cart's stock is accurate.
      const canceledSession = searchParams.get('canceled') && searchParams.get('session_id');
      if (canceledSession) {
        await cancelCheckout(canceledSession).catch(() => {});
        if (isCurrent) {
          setNotice('Payment was canceled. Nothing was charged and your cart is just as you left it.');
          setSearchParams({}, { replace: true });
        }
      }

      try {
        const [cartResponse, account] = await Promise.all([getCart(), getCurrentUser().catch(() => null)]);
        if (!isCurrent) return;
        setCart(cartResponse);
        if (account?.address) {
          const savedAddress = splitAddress(account.address);
          setStreet((current) => current || savedAddress.street);
          setCity((current) => current || savedAddress.city);
          setState((current) => current || savedAddress.state);
          setZip((current) => current || savedAddress.zip);
        }
      } catch (loadError) {
        if (isCurrent) setError(loadError.message || 'Unable to load your cart.');
      } finally {
        if (isCurrent) setIsLoading(false);
      }
    }

    load();
    return () => {
      isCurrent = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isLoggedIn]);

  async function handlePay(event) {
    event.preventDefault();
    setError('');
    setAddressError(false);


    const hasValidStreet = street.trim().length >= 3;
    const hasValidCity = /^[A-Za-z .'-]+$/.test(city.trim())
    const hasValidState = /^[A-Za-z]{2}$/.test(state.trim())
    const hasValidZip =  /^\d{5}(?:-\d{4})?$/.test(zip.trim());


    if (!hasValidStreet) {
      setAddressError(true);
      setError('Please enter a correct street.');
      return;
    }
    if (!hasValidCity) {
      setAddressError(true);
      setError('Please enter a correct city.');
      return;
    }
    if (!hasValidState) {
      setAddressError(true);
      setError('Please enter a correct state.');
      return;
    }
    if (!hasValidZip) {
      setAddressError(true);
      setError('Please enter a correct ZIP code.');
      return;
    }
    const address = 
    {
      "street" : street.trim(),
      "city" : city.trim(),
      "state" : state.trim(),
      "zip" : zip.trim()
    };
    setIsPaying(true);
    try {
      const { url } = await checkoutCart(address);
      window.location.assign(url);
    } catch (payError) {
      const addressWasRejected = payError.status === 400
        && /address|verified/i.test(payError.message || '');
      setAddressError(addressWasRejected);
      setError(addressWasRejected
        ? 'Please enter a correct address.'
        : (payError.message || 'Checkout failed. Please try again.'));
      setIsPaying(false);
      getCart().then(setCart).catch(() => {});
    }
  }

  const items = cart?.items || [];
  const summary = {
    itemCount: items.reduce((total, item) => total + item.quantity, 0),
    totalWeight: Number(cart?.totalWeight ?? 0),
    subtotal: Number(cart?.subtotal ?? 0),
    deliveryFee: Number(cart?.deliveryFee ?? 0),
    tax: Number(cart?.tax ?? 0),
    total: Number(cart?.total ?? 0),
  };

  let content;
  if (!isLoggedIn) {
    content = (
      <section className="mt-8 rounded-2xl border-2 border-brand-green-100 bg-white p-8 text-center">
        <p className="text-ink/75">Log in to check out.</p>
        <Link to="/login" className="mt-5 inline-flex rounded-xl bg-brand-green-600 px-5 py-3 font-display font-bold text-white no-underline hover:bg-brand-green-700">log in</Link>
      </section>
    );
  } else if (isLoading) {
    content = <p className="mt-8 rounded-2xl bg-white p-8 text-center text-ink/65">loading checkout...</p>;
  } else if (items.length === 0) {
    content = (
      <section className="mt-8 rounded-2xl border-2 border-dashed border-brand-green-100 bg-white p-8 text-center">
        <p className="font-display text-xl font-black text-brand-green-700">your cart is empty</p>
        <Link to="/shop" className="mt-5 inline-flex rounded-xl border-2 border-brand-green-600 px-5 py-3 font-display font-bold text-brand-green-700 no-underline hover:bg-brand-green-50">go shopping</Link>
      </section>
    );
  } else {
    content = (
      <div className="mt-6 grid items-start gap-7 lg:grid-cols-[minmax(0,1fr)_25rem]">
        <form onSubmit={handlePay} className="grid gap-6 rounded-2xl border-2 border-brand-green-100 bg-white p-6">
          <section aria-labelledby="items-heading">
            <h2 id="items-heading" className="font-display text-xl font-black text-brand-green-700">items</h2>
            <ul className="mt-3 divide-y divide-brand-green-100">
              {items.map((item) => (
                <li key={item.productID ?? item.cartItemID} className="flex justify-between gap-4 py-2 text-ink/80">
                  <span>{item.quantity} × {item.productName}</span>
                  <span className="tabular-nums">{formatMoney(item.unitPrice * item.quantity)}</span>
                </li>
              ))}
            </ul>
          </section>

          <fieldSet className="grid gap-2">
            <legend className="flex items-center gap-2 font-display text-xl font-black text-brand-green-700">
              deliver to
              {addressError && <span className="font-sans text-2xl font-black leading-none text-red-600" aria-label="Address error">!</span>}
            </legend>
            <div className="grid min-w-0 gap-3 sm:grid-cols-[minmax(0,2fr)_minmax(0,1.2fr)_minmax(4rem,0.6fr)_minmax(6rem,0.8fr)]">
              <label className="grid min-w-0 gap-1">
                <span className="text-sm font-bold text-ink/70">street address</span>
                <input
                  id="checkout-street"
                  value={street}
                  onChange={(event) => { setStreet(event.target.value); setAddressError(false); }}
                  required
                  placeholder="Street address"
                  className="min-w-0 w-full rounded-lg border-2 border-brand-green-100 bg-paper px-3 py-2 text-ink outline-none focus:border-brand-green-500"
                />
              </label>
              <label className="grid min-w-0 gap-1">
                <span className="text-sm font-bold text-ink/70">city</span>
                <input
                  id="checkout-city"
                  value={city}
                  onChange={(event) => { setCity(event.target.value); setAddressError(false); }}
                  required
                  placeholder="City"
                  className="min-w-0 w-full rounded-lg border-2 border-brand-green-100 bg-paper px-3 py-2 text-ink outline-none focus:border-brand-green-500"
                />
              </label>
              <label className="grid min-w-0 gap-1">
                <span className="text-sm font-bold text-ink/70">state</span>
                <input
                  id="checkout-state"
                  value={state}
                  onChange={(event) => { setState(event.target.value); setAddressError(false); }}
                  required
                  maxLength={2}
                  placeholder="State"
                  className="min-w-0 w-full rounded-lg border-2 border-brand-green-100 bg-paper px-3 py-2 text-ink uppercase outline-none focus:border-brand-green-500"
                />
              </label>
              <label className="grid min-w-0 gap-1">
                <span className="text-sm font-bold text-ink/70">ZIP code</span>
                <input
                  id="checkout-zip"
                  value={zip}
                  onChange={(event) => { setZip(event.target.value); setAddressError(false); }}
                  required
                  inputMode="numeric"
                  placeholder="ZIP code"
                  className="min-w-0 w-full rounded-lg border-2 border-brand-green-100 bg-paper px-3 py-2 text-ink outline-none focus:border-brand-green-500"
                />
              </label>
            </div>
          </fieldSet>

          <button
            type="submit"
            disabled={isPaying || !street.trim() || !city.trim() || !state.trim() || !zip.trim()}
            className="flex min-h-12 w-full items-center justify-center rounded-xl bg-brand-orange-400 px-5 font-display font-bold text-brand-green-700 hover:bg-brand-orange-500 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {isPaying ? 'opening secure payment…' : `pay ${formatMoney(summary.total)}`}
          </button>
          <p className="-mt-3 text-center text-xs text-ink/55">Payments are handled by Stripe.</p>
        </form>

        <CartSidebar summary={summary} checkoutLink={false} />
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-paper px-5 pb-10 sm:px-8 lg:px-12">
      <div className="mx-auto max-w-7xl">
        <Header showCart />
        <main className="pt-8">
          <h1 className="font-display text-4xl font-black tracking-tight text-ink sm:text-5xl">checkout</h1>
          {notice && <p className="mt-6 rounded-xl bg-brand-orange-100 p-4 text-ink/80" role="status">{notice}</p>}
          {error && <p className="mt-6 rounded-xl border border-red-200 bg-red-50 p-4 text-red-700" role="alert">{error}</p>}
          {content}
          {items.length > 0 && (
            <Link to="/cart" className="mt-7 inline-flex items-center gap-2 font-display font-bold text-brand-green-700 no-underline hover:text-brand-orange-500">
              <span aria-hidden="true">←</span>
              back to cart
            </Link>
          )}
        </main>
      </div>
    </div>
  );
}

export default CheckoutPage;
