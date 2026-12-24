package com.example.girlssafety;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.ContactCodec;
import com.example.girlssafety.data.PhoneNumbers;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Sheet;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.UUID;

/** Trusted contacts. Saved on the phone first; backed up to the account when signed in. */
public class ContactsFragment extends Fragment implements ContactAdapter.OnContactActionListener {
    /**
     * The most the backup accepts (firestore.rules). SmsSender spaces out texts to long lists, because Android
     * blocks an app that sends more than 30 SMS parts in a minute.
     */
    private static final int MAX_CONTACTS = 50;

    private SafetyStore store;
    private List<Contact> contacts;
    private ContactAdapter adapter;
    private ActivityResultLauncher<Intent> picker;

    private BaseActivity host;
    private View root;
    private final ItemTouchHelper touch = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP | ItemTouchHelper.DOWN, ItemTouchHelper.START | ItemTouchHelper.END) {
        private boolean moved;

        @Override
        public boolean isLongPressDragEnabled() {
            return contacts.size() > 1;
        }

        @Override
        public boolean onMove(@NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder from,
                              @NonNull RecyclerView.ViewHolder to) {
            int a = from.getBindingAdapterPosition();
            int b = to.getBindingAdapterPosition();
            contacts.add(b, contacts.remove(a));
            adapter.notifyItemMoved(a, b);
            from.itemView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            moved = true;
            return true;
        }

        @Override
        public void clearView(@NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder holder) {
            super.clearView(list, holder);
            if (!moved) return;
            moved = false;
            // After the drop animation, so the badge of the first contact is redrawn on a settled list.
            list.post(ContactsFragment.this::save);
        }

        /** A bin appears behind a card that is being swiped away. */
        @Override
        public void onChildDraw(@NonNull Canvas canvas, @NonNull RecyclerView list,
                                @NonNull RecyclerView.ViewHolder holder, float dx, float dy, int action, boolean active) {
            Drawable bin = AppCompatResources.getDrawable(host, R.drawable.ic_delete);
            if (action == ItemTouchHelper.ACTION_STATE_SWIPE && dx != 0 && bin != null) {
                View card = holder.itemView;
                float dp = getResources().getDisplayMetrics().density;
                Paint back = new Paint(Paint.ANTI_ALIAS_FLAG);
                back.setColor(ContextCompat.getColor(host, R.color.surface_variant));
                canvas.drawRoundRect(card.getLeft(), card.getTop(), card.getRight(), card.getBottom(),
                        24 * dp, 24 * dp, back);
                int size = Math.round(24 * dp);
                int left = dx > 0 ? card.getLeft() + size : card.getRight() - 2 * size;
                int top = (card.getTop() + card.getBottom() - size) / 2;
                bin.setTint(ContextCompat.getColor(host, R.color.error));
                bin.setBounds(left, top, left + size, top + size);
                bin.draw(canvas);
            }
            super.onChildDraw(canvas, list, holder, dx, dy, action, active);
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {
            onDelete(holder.getBindingAdapterPosition());
        }
    });

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        picker = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            Uri uri = result.getData() == null ? null : result.getData().getData();
            if (uri != null) onPicked(uri);
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_contacts, parent, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        root = view;
        host = (BaseActivity) requireActivity();
        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        if (host instanceof MainActivity) host.setUpTab(toolbar, R.string.contacts_title);
        else host.setUpToolbar(toolbar, R.string.contacts_title);
        store = new SafetyStore(host);
        contacts = store.contacts();
        RecyclerView list = view.findViewById(R.id.contactRecyclerView);
        adapter = new ContactAdapter(contacts, host.hasRoom(), this);
        list.setLayoutManager(new LinearLayoutManager(host));
        list.setAdapter(adapter);
        touch.attachToRecyclerView(list);
        view.findViewById(R.id.fab_add_number).setOnClickListener(v -> chooseSource());
        view.findViewById(R.id.btn_backup).setOnClickListener(v ->
                startActivity(new Intent(host, LoginActivity.class)));
        showContacts();
        AccountSync.sync(host, ok -> reload());
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        if (getView() == null) return;
        contacts.clear();
        contacts.addAll(store.contacts());
        showContacts();
    }

    private void showContacts() {
        if (getView() == null) return; // A backup can finish after the screen has closed.
        adapter.notifyDataSetChanged();
        root.findViewById(R.id.empty).setVisibility(contacts.isEmpty() ? View.VISIBLE : View.GONE);
        TextView info = root.findViewById(R.id.backup_status);
        boolean signedIn = AccountSync.isSignedIn();
        info.setText(!signedIn ? R.string.backup_off
                : store.hasUnsyncedChanges() ? R.string.backup_pending : R.string.backup_done);
        root.findViewById(R.id.btn_backup).setVisibility(signedIn ? View.GONE : View.VISIBLE);
    }

    private void chooseSource() {
        if (contacts.size() >= MAX_CONTACTS) {
            new MaterialAlertDialogBuilder(host).setTitle(R.string.max_contacts_title)
                    .setMessage(R.string.max_contacts_text).setPositiveButton(R.string.ok, null).show();
            return;
        }
        new Sheet(host, getString(R.string.add_contact))
                // The system picker shares only the chosen number, so no contacts permission.
                .add(R.drawable.ic_people, R.string.pick_from_phone, null, () -> {
                    try {
                        picker.launch(new Intent(Intent.ACTION_PICK,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_URI));
                    } catch (ActivityNotFoundException e) {
                        host.toast(R.string.no_app_for_action);
                    }
                })
                .add(R.drawable.ic_edit, R.string.type_number, null, () -> showContactDialog(-1, new Contact("")))
                .show();
    }

    private void onPicked(Uri uri) {
        String[] columns = {ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER};
        try (Cursor cursor = host.getContentResolver().query(uri, columns, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                showContactDialog(-1, new Contact(cursor.getString(0), cursor.getString(1)));
            }
        } catch (SecurityException e) {
            host.toast(R.string.pick_failed);
        }
    }

    private void showContactDialog(int position, Contact old) {
        View view = getLayoutInflater().inflate(R.layout.dialog_add_contact, null);
        TextInputEditText nameField = view.findViewById(R.id.contactName);
        TextInputEditText phoneField = view.findViewById(R.id.contactNumber);
        TextInputLayout nameLayout = view.findViewById(R.id.contactNameLayout);
        TextInputLayout phoneLayout = view.findViewById(R.id.contactNumberLayout);
        MaterialAutoCompleteTextView relationField = view.findViewById(R.id.contactRelation);
        nameField.setText(old.getName());
        phoneField.setText(old.getPhoneNumber());
        String[] relations = new String[Relationship.values().length];
        for (int i = 0; i < relations.length; i++) relations[i] = getString(Relationship.values()[i].label);
        relationField.setSimpleItems(relations);
        relationField.setText(getString(Relationship.of(old.getRelationship()).label), false);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(host);
        AlertDialog dialog = builder
                .setTitle(position < 0 ? R.string.add_contact : R.string.edit_contact)
                .setView(view)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .show();
        // Set here so an invalid number keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = String.valueOf(nameField.getText()).trim();
            String number = String.valueOf(phoneField.getText());
            int existing = ContactCodec.indexOf(contacts, number);
            nameLayout.setError(name.isEmpty() ? getString(R.string.error_name) : null);
            phoneLayout.setError(null);
            if (!PhoneNumbers.isValid(number)) {
                phoneLayout.setError(getString(R.string.error_phone));
            } else if (existing >= 0 && (position < 0 || existing != indexOfId(old.getId()))) {
                phoneLayout.setError(getString(R.string.error_duplicate));
            } else if (!name.isEmpty()) {
                String relation = String.valueOf(relationField.getText());
                String key = "";
                for (Relationship r : Relationship.values()) if (getString(r.label).equals(relation)) key = r.key;
                long now = System.currentTimeMillis();
                // The list may have been synced while this dialog was open, so look the contact up again.
                int place = indexOfId(old.getId());
                boolean isNew = position < 0 || place < 0;
                Contact contact = new Contact(isNew ? UUID.randomUUID().toString() : old.getId(), name,
                        PhoneNumbers.normalize(number), key, isNew ? now : old.getCreatedAt(), now);
                if (isNew) contacts.add(contact);
                else contacts.set(place, contact);
                save();
                dialog.dismiss();
            }
        });
    }

    private int indexOfId(String id) {
        for (int i = 0; i < contacts.size(); i++) if (contacts.get(i).getId().equals(id)) return i;
        return -1;
    }

    @Override
    public void onDrag(RecyclerView.ViewHolder holder) {
        touch.startDrag(holder);
    }

    @Override
    public void onCall(int position) {
        host.dial(contacts.get(position).getPhoneNumber());
    }

    @Override
    public void onOpen(int position) {
        Contact c = contacts.get(position);
        Sheet sheet = new Sheet(host, c.getLabel())
                .add(R.drawable.ic_phone, R.string.call, c.getPhoneNumber(), () -> host.dial(c.getPhoneNumber()))
                .add(R.drawable.ic_edit, R.string.edit_contact, null,
                        () -> showContactDialog(position, c));
        if (position > 0) {
            sheet.add(R.drawable.ic_arrow_up, R.string.move_to_top, getString(R.string.move_to_top_text), () -> {
                int place = indexOfId(c.getId());
                if (place < 0) return;
                contacts.add(0, contacts.remove(place));
                save();
            });
        }
        sheet.add(R.drawable.ic_delete, R.string.remove, getString(R.string.remove_text), () -> onDelete(indexOfId(c.getId())))
                .show();
    }

    private void onDelete(int position) {
        if (position < 0) return;
        Contact c = contacts.get(position);
        new MaterialAlertDialogBuilder(host)
                .setTitle(getString(R.string.remove_title, c.getLabel()))
                .setMessage(R.string.remove_text)
                .setPositiveButton(R.string.remove, (dialog, which) -> {
                    int place = indexOfId(c.getId());
                    if (place >= 0) contacts.remove(place);
                    save();
                })
                .setNegativeButton(R.string.cancel, null)
                // Brings a swiped card back when nothing was removed.
                .setOnDismissListener(d -> adapter.notifyDataSetChanged())
                .show();
    }

    private void save() {
        store.saveContacts(contacts);
        showContacts();
        AccountSync.sync(host, ok -> reload());
    }
}
