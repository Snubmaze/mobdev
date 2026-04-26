package ru.lab.contacts

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class Contact(val name: String?, val phoneNumber: String?, val email: String?)

fun Context.fetchAllContacts(): List<Contact> {
    val selection = "${ContactsContract.Data.MIMETYPE} IN (?,?)"
    val args = arrayOf(
        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
    )
    data class Builder(val name: String?, var phone: String? = null, var email: String? = null)
    val map = linkedMapOf<Long, Builder>()

    contentResolver.query(
        ContactsContract.Data.CONTENT_URI, null, selection, args,
        "${ContactsContract.Data.DISPLAY_NAME} ASC"
    ).use { cursor ->
        if (cursor == null) return emptyList()
        while (cursor.moveToNext()) {
            val id   = cursor.getColumnIndex(ContactsContract.Data.CONTACT_ID)
                          .takeIf { it >= 0 }?.let { cursor.getLong(it) }   ?: continue
            val name = cursor.getColumnIndex(ContactsContract.Data.DISPLAY_NAME)
                          .takeIf { it >= 0 }?.let { cursor.getString(it) }
            val mime = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                          .takeIf { it >= 0 }?.let { cursor.getString(it) } ?: continue
            val data = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                          .takeIf { it >= 0 }?.let { cursor.getString(it) }
            val b = map.getOrPut(id) { Builder(name) }
            when (mime) {
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE ->
                    if (b.phone == null) b.phone = data
                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE ->
                    if (b.email == null) b.email = data
            }
        }
    }
    return map.values.map { Contact(it.name, it.phone, it.email) }
}


class ContactsViewModel(application: Application) : AndroidViewModel(application) {
    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())
    val contacts: StateFlow<List<Contact>> = _contacts
    private var loaded = false

    fun loadContacts() {
        if (loaded) return
        loaded = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _contacts.value = getApplication<Application>().fetchAllContacts()
            } catch (e: SecurityException) {
                loaded = false
            }
        }
    }
}


class MainActivity : ComponentActivity() {
    private val viewModel: ContactsViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                val alreadyGranted = remember {
                    ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) ==
                            PackageManager.PERMISSION_GRANTED
                }
                var permissionGranted by rememberSaveable { mutableStateOf(alreadyGranted) }
                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted -> permissionGranted = granted }

                LaunchedEffect(Unit) {
                    if (!alreadyGranted) launcher.launch(Manifest.permission.READ_CONTACTS)
                }
                LaunchedEffect(permissionGranted) {
                    if (permissionGranted) viewModel.loadContacts()
                }

                val contacts by viewModel.contacts.collectAsState()
                var selected by remember { mutableStateOf<Contact?>(null) }

                Scaffold(
                    topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }
                ) { pvs ->
                    Box(Modifier.padding(pvs)) {
                        if (!permissionGranted) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.permission_denied))
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(contacts) { contact ->
                                    Text(
                                        text = contact.name ?: stringResource(R.string.unknown_name),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selected = contact }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }

                selected?.let { contact ->
                    AlertDialog(
                        onDismissRequest = { selected = null },
                        title = { Text(contact.name ?: stringResource(R.string.unknown_name)) },
                        text = {
                            Column {
                                Text(stringResource(R.string.phone_label,
                                    contact.phoneNumber ?: stringResource(R.string.not_available)))
                                Text(stringResource(R.string.email_label,
                                    contact.email ?: stringResource(R.string.not_available)))
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { selected = null }) {
                                Text(stringResource(R.string.close))
                            }
                        }
                    )
                }
            }
        }
    }
}
