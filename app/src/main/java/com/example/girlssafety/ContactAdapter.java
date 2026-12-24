package com.example.girlssafety;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.girlssafety.ui.Avatar;

import java.util.List;

public class ContactAdapter extends RecyclerView.Adapter<ContactAdapter.ContactViewHolder> {

    private final List<Contact> contacts;
    private final OnContactActionListener listener;
    private final boolean showCall;

    public interface OnContactActionListener {
        void onOpen(int position);

        void onCall(int position);

        void onDrag(RecyclerView.ViewHolder holder);
    }

    public ContactAdapter(List<Contact> contacts, boolean showCall, OnContactActionListener listener) {
        this.showCall = showCall;
        this.contacts = contacts;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ContactViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_contact, parent, false);
        return new ContactViewHolder(view);
    }

    @SuppressLint("ClickableViewAccessibility") // The menu that opens on tap has "Move to top".
    @Override
    public void onBindViewHolder(@NonNull ContactViewHolder holder, int position) {
        Contact contact = contacts.get(position);
        holder.name.setText(contact.getLabel());
        String relation = contact.getRelationship().isEmpty() ? ""
                : " \u00B7 " + holder.number.getContext().getString(Relationship.of(contact.getRelationship()).label);
        holder.number.setText(contact.getPhoneNumber() + relation);
        holder.number.setVisibility(contact.getName().isEmpty() ? View.GONE : View.VISIBLE);
        Avatar.show(holder.initial, contact);
        boolean several = contacts.size() > 1;
        holder.order.setText(String.valueOf(position + 1));
        holder.order.setVisibility(several ? View.VISIBLE : View.GONE);
        // The menu that opens on tap has "Call" too.
        holder.call.setVisibility(showCall ? View.VISIBLE : View.GONE);
        holder.call.setContentDescription(holder.call.getContext().getString(R.string.call_named, contact.getLabel()));
        holder.call.setOnClickListener(v -> {
            int p = holder.getBindingAdapterPosition();
            if (p != RecyclerView.NO_POSITION) listener.onCall(p);
        });
        holder.first.setVisibility(several && position == 0 ? View.VISIBLE : View.GONE);
        holder.drag.setVisibility(several ? View.VISIBLE : View.GONE);
        holder.drag.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) listener.onDrag(holder);
            return false;
        });
        holder.itemView.setOnClickListener(v -> {
            int p = holder.getBindingAdapterPosition();
            if (p != RecyclerView.NO_POSITION) listener.onOpen(p);
        });
    }

    @Override
    public int getItemCount() {
        return contacts.size();
    }

    static class ContactViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView number;
        final TextView initial;
        final View first;
        final View drag;
        final TextView order;
        final View call;

        ContactViewHolder(View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tvContactName);
            number = itemView.findViewById(R.id.tvContactNumber);
            initial = itemView.findViewById(R.id.tv_contact_initial);
            first = itemView.findViewById(R.id.first_badge);
            drag = itemView.findViewById(R.id.drag);
            order = itemView.findViewById(R.id.order);
            call = itemView.findViewById(R.id.call);
        }
    }
}
