import { useState } from "react";

export function isValidAddress(address) {
  return (
    address.street.trim().length > 0 &&
    address.city.trim().length > 0 &&
    /^[A-Za-z]{2}$/.test(address.state.trim()) &&
    /^\d{5}(-\d{4})?$/.test(address.zip.trim())
  );
}

export function useAddress(
  initialValues = { street: '', city: '', state: '', zip: '' },
  onAddressChange
) {
  const [address, setAddress] = useState(initialValues);

  const handleChange = (e) => {
    const { name, value } = e.target;
    const next = { ...address, [name]: value };
    setAddress(next);

    if (onAddressChange) {
      onAddressChange({ target: { name: 'address', value: next } });
    }
  };

  return [address, handleChange, setAddress];
}

export function splitAddress(value = '') {
  const match = value
    .replace(/\s*,?\s*\n\s*/g, ', ')
    .match(/^\s*(.+?)\s*,\s*([^,]+?)\s*,\s*([A-Za-z]{2})[\s,]+(\d{5}(?:-\d{4})?)\s*$/);
  return match
    ? { street: match[1], city: match[2], state: match[3], zip: match[4] }
    : { street: value, city: '', state: '', zip: '' };
}

function AddressComponent({ address, onChange }) {
  const [addressError, setAddressError] = useState(false);

  // Clears the red error as soon as all 4 fields become valid
  const handleInputChange = (e) => {
    onChange(e);
    if (addressError) {
      const next = { ...address, [e.target.name]: e.target.value };
      if (isValidAddress(next)) {
        setAddressError(false);
      }
    }
  };

  return (
      <div className="space-y-5">
        {/* Fires automatically when the parent <form> submits and any input inside fails validation */}
        <fieldset
          className="grid gap-2"
          onInvalid={() => setAddressError(true)}
        >
          <div className="grid min-w-0 gap-3 sm:grid-cols-[minmax(0,2fr)_minmax(0,1.2fr)_minmax(4rem,0.6fr)_minmax(6rem,0.8fr)]">
            <label className="grid min-w-0 gap-1">
              <span className="block min-h-10 text-sm font-bold leading-5 text-ink/70">STREET ADDRESS</span>
              <input
                id="address-street"
                name="street"
                value={address.street}
                onChange={handleInputChange}
                pattern=".*\S+.*"
                placeholder="Street address, apt/suite/unit"
                className="min-h-12 w-full rounded-xl border-2 border-brand-green-100 bg-brand-green-50 px-4 text-ink outline-none focus:border-brand-green-600"
              />
            </label>

            <label className="grid min-w-0 gap-1">
              <span className="block min-h-10 text-sm font-bold leading-5 text-ink/70">CITY</span>
              <input
                id="address-city"
                name="city"
                value={address.city}
                onChange={handleInputChange}
                pattern=".*\S+.*"
                placeholder="City"
                className="min-h-12 w-full rounded-xl border-2 border-brand-green-100 bg-brand-green-50 px-4 text-ink outline-none focus:border-brand-green-600"
              />
            </label>

            <label className="grid min-w-0 gap-1">
              <span className="block min-h-10 text-sm font-bold leading-5 text-ink/70">STATE</span>
              <input
                id="address-state"
                name="state"
                value={address.state}
                onChange={handleInputChange}
                maxLength={2}
                pattern="[A-Za-z]{2}"
                placeholder="State"
                className="min-h-12 w-full rounded-xl border-2 border-brand-green-100 bg-brand-green-50 px-4 text-ink outline-none focus:border-brand-green-600"
              />
            </label>

            <label className="grid min-w-0 gap-1">
              <span className="block min-h-10 text-sm font-bold leading-5 text-ink/70">ZIP CODE</span>
              <input
                id="address-zip"
                name="zip"
                value={address.zip}
                onChange={handleInputChange}
                inputMode="numeric"
                pattern="\d{5}(-\d{4})?"
                placeholder="ZIP code"
                className="min-h-12 w-full rounded-xl border-2 border-brand-green-100 bg-brand-green-50 px-4 text-ink outline-none focus:border-brand-green-600"
              />
            </label>
          </div>

          {addressError && (
            <p className="text-sm font-bold text-red-600">
              Please enter a valid street, city, 2-letter state, and 5-digit ZIP code.
            </p>
          )}
        </fieldset>
      </div>
  );
}

export default AddressComponent;
